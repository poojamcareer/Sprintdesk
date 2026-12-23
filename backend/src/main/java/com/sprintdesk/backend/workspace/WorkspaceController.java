package com.sprintdesk.backend.workspace;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.security.AuthenticatedUser;
import com.sprintdesk.backend.workspace.dto.CreateWorkspaceRequest;
import com.sprintdesk.backend.workspace.dto.MemberResponse;
import com.sprintdesk.backend.workspace.dto.UpdateWorkspaceRequest;
import com.sprintdesk.backend.workspace.dto.WorkspaceResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces")
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @PostMapping
    public ResponseEntity<WorkspaceResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
                                                    @Valid @RequestBody CreateWorkspaceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.create(principal.id(), request));
    }

    @GetMapping
    public List<WorkspaceResponse> listMine(@AuthenticationPrincipal AuthenticatedUser principal) {
        return workspaceService.listMine(principal.id());
    }

    @GetMapping("/{workspaceId}")
    public WorkspaceResponse get(@AuthenticationPrincipal AuthenticatedUser principal,
                                 @PathVariable UUID workspaceId) {
        return workspaceService.get(principal.id(), workspaceId);
    }

    @PatchMapping("/{workspaceId}")
    public WorkspaceResponse rename(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @PathVariable UUID workspaceId,
                                    @Valid @RequestBody UpdateWorkspaceRequest request) {
        return workspaceService.rename(principal.id(), workspaceId, request);
    }

    @DeleteMapping("/{workspaceId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId) {
        workspaceService.delete(principal.id(), workspaceId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{workspaceId}/members")
    public List<MemberResponse> listMembers(@AuthenticationPrincipal AuthenticatedUser principal,
                                            @PathVariable UUID workspaceId) {
        return workspaceService.listMembers(principal.id(), workspaceId);
    }
}