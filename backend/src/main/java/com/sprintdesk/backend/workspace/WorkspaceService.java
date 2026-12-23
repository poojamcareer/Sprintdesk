package com.sprintdesk.backend.workspace;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.workspace.dto.CreateWorkspaceRequest;
import com.sprintdesk.backend.workspace.dto.MemberResponse;
import com.sprintdesk.backend.workspace.dto.UpdateWorkspaceRequest;
import com.sprintdesk.backend.workspace.dto.WorkspaceResponse;

@Service
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WorkspaceAccessService access;

    public WorkspaceService(WorkspaceRepository workspaceRepository,
                            WorkspaceMemberRepository memberRepository,
                            UserRepository userRepository,
                            WorkspaceAccessService access) {
        this.workspaceRepository = workspaceRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.access = access;
    }

    @Transactional
    public WorkspaceResponse create(UUID userId, CreateWorkspaceRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String name = request.name().trim();
        Workspace workspace = workspaceRepository.save(new Workspace(name, generateSlug(name), userId));
        WorkspaceMember owner = memberRepository.save(new WorkspaceMember(workspace, user, WorkspaceRole.OWNER));

        return WorkspaceResponse.of(workspace, owner.getRole());
    }

    @Transactional(readOnly = true)
    public List<WorkspaceResponse> listMine(UUID userId) {
        return memberRepository.findAllByUserId(userId).stream()
                .map(member -> WorkspaceResponse.of(member.getWorkspace(), member.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkspaceResponse get(UUID userId, UUID workspaceId) {
        WorkspaceMember member = access.requireMembership(workspaceId, userId);
        return WorkspaceResponse.of(member.getWorkspace(), member.getRole());
    }

    @Transactional
    public WorkspaceResponse rename(UUID userId, UUID workspaceId, UpdateWorkspaceRequest request) {
        WorkspaceMember member = access.requireRole(workspaceId, userId, WorkspaceRole.ADMIN);
        member.getWorkspace().rename(request.name().trim());
        return WorkspaceResponse.of(member.getWorkspace(), member.getRole());
    }

    @Transactional
    public void delete(UUID userId, UUID workspaceId) {
        access.requireRole(workspaceId, userId, WorkspaceRole.OWNER);
        workspaceRepository.deleteWorkspaceById(workspaceId);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(UUID userId, UUID workspaceId) {
        access.requireMembership(workspaceId, userId);
        return memberRepository.findAllByWorkspaceId(workspaceId).stream()
                .map(MemberResponse::from)
                .toList();
    }

    private String generateSlug(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-");
        if (base.length() > 40) {
            base = base.substring(0, 40);
        }
        base = base.replaceAll("(^-+|-+$)", "");
        if (base.isEmpty()) {
            base = "workspace";
        }
        return base + "-" + UUID.randomUUID().toString().substring(0, 6);
    }
}