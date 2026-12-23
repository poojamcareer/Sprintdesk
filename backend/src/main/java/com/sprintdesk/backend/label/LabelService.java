package com.sprintdesk.backend.label;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.ConflictException;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.label.dto.LabelRequest;
import com.sprintdesk.backend.label.dto.LabelResponse;
import com.sprintdesk.backend.workspace.WorkspaceAccessService;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@Service
public class LabelService {

    private final LabelRepository labelRepository;
    private final WorkspaceAccessService access;

    public LabelService(LabelRepository labelRepository, WorkspaceAccessService access) {
        this.labelRepository = labelRepository;
        this.access = access;
    }

    @Transactional
    public LabelResponse create(UUID actorId, UUID workspaceId, LabelRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        String name = request.name().trim();
        if (labelRepository.nameTaken(workspaceId, name.toLowerCase(Locale.ROOT))) {
            throw new ConflictException("A label with this name already exists");
        }
        Label label = labelRepository.saveAndFlush(
                new Label(workspaceId, name, request.color().toUpperCase(Locale.ROOT)));
        return LabelResponse.from(label);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> list(UUID actorId, UUID workspaceId) {
        access.requireMembership(workspaceId, actorId);
        return labelRepository.findAllInWorkspace(workspaceId).stream()
                .map(LabelResponse::from)
                .toList();
    }

    @Transactional
    public LabelResponse update(UUID actorId, UUID workspaceId, UUID labelId, LabelRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        Label label = find(workspaceId, labelId);

        String name = request.name().trim();
        if (labelRepository.nameTakenByAnother(workspaceId, name.toLowerCase(Locale.ROOT), labelId)) {
            throw new ConflictException("A label with this name already exists");
        }
        label.update(name, request.color().toUpperCase(Locale.ROOT));
        return LabelResponse.from(labelRepository.saveAndFlush(label));
    }

    @Transactional
    public void delete(UUID actorId, UUID workspaceId, UUID labelId) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        find(workspaceId, labelId);
        labelRepository.deleteInWorkspace(labelId, workspaceId);
    }

    private Label find(UUID workspaceId, UUID labelId) {
        return labelRepository.findInWorkspace(labelId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found"));
    }
}