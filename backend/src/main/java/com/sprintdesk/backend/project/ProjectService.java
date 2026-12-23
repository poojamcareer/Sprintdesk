package com.sprintdesk.backend.project;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.ConflictException;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.project.dto.CreateProjectRequest;
import com.sprintdesk.backend.project.dto.ProjectResponse;
import com.sprintdesk.backend.project.dto.UpdateProjectRequest;
import com.sprintdesk.backend.workspace.WorkspaceAccessService;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final WorkspaceAccessService access;

    public ProjectService(ProjectRepository projectRepository, WorkspaceAccessService access) {
        this.projectRepository = projectRepository;
        this.access = access;
    }

    @Transactional
    public ProjectResponse create(UUID actorId, UUID workspaceId, CreateProjectRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        String key = request.key().toUpperCase(Locale.ROOT);
        if (projectRepository.existsByWorkspaceIdAndProjectKey(workspaceId, key)) {
            throw new ConflictException("A project with this key already exists in the workspace");
        }

        Project project = projectRepository.saveAndFlush(new Project(
                workspaceId, key, request.name().trim(), clean(request.description()), actorId));
        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(UUID actorId, UUID workspaceId, boolean archived) {
        access.requireMembership(workspaceId, actorId);
        return projectRepository.findAllInWorkspace(workspaceId, archived).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(UUID actorId, UUID workspaceId, UUID projectId) {
        access.requireMembership(workspaceId, actorId);
        return ProjectResponse.from(find(workspaceId, projectId));
    }

    @Transactional
    public ProjectResponse update(UUID actorId, UUID workspaceId, UUID projectId, UpdateProjectRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        Project project = find(workspaceId, projectId);

        if (project.isArchived()) {
            throw new ConflictException("Archived projects are read-only; unarchive the project first");
        }
        project.updateDetails(request.name().trim(), clean(request.description()));
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse setArchived(UUID actorId, UUID workspaceId, UUID projectId, boolean archived) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        Project project = find(workspaceId, projectId);
        project.setArchived(archived);
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(UUID actorId, UUID workspaceId, UUID projectId) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        Project project = find(workspaceId, projectId);

        if (!project.isArchived()) {
            throw new ConflictException("Archive the project before deleting it");
        }
        projectRepository.deleteInWorkspace(projectId, workspaceId);
    }

    private Project find(UUID workspaceId, UUID projectId) {
        return projectRepository.findInWorkspace(projectId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}