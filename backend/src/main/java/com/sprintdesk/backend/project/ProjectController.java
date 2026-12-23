package com.sprintdesk.backend.project;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.project.dto.CreateProjectRequest;
import com.sprintdesk.backend.project.dto.ProjectResponse;
import com.sprintdesk.backend.project.dto.UpdateProjectRequest;
import com.sprintdesk.backend.security.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
                                                  @PathVariable UUID workspaceId,
                                                  @Valid @RequestBody CreateProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.create(principal.id(), workspaceId, request));
    }

    @GetMapping
    public List<ProjectResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @PathVariable UUID workspaceId,
                                      @RequestParam(defaultValue = "false") boolean archived) {
        return projectService.list(principal.id(), workspaceId, archived);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal AuthenticatedUser principal,
                               @PathVariable UUID workspaceId,
                               @PathVariable UUID projectId) {
        return projectService.get(principal.id(), workspaceId, projectId);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
                                  @PathVariable UUID workspaceId,
                                  @PathVariable UUID projectId,
                                  @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.update(principal.id(), workspaceId, projectId, request);
    }

    @PostMapping("/{projectId}/archive")
    public ProjectResponse archive(@AuthenticationPrincipal AuthenticatedUser principal,
                                   @PathVariable UUID workspaceId,
                                   @PathVariable UUID projectId) {
        return projectService.setArchived(principal.id(), workspaceId, projectId, true);
    }

    @PostMapping("/{projectId}/unarchive")
    public ProjectResponse unarchive(@AuthenticationPrincipal AuthenticatedUser principal,
                                     @PathVariable UUID workspaceId,
                                     @PathVariable UUID projectId) {
        return projectService.setArchived(principal.id(), workspaceId, projectId, false);
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID projectId) {
        projectService.delete(principal.id(), workspaceId, projectId);
        return ResponseEntity.noContent().build();
    }
}