package com.sprintdesk.backend.workspace.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.workspace.Workspace;
import com.sprintdesk.backend.workspace.WorkspaceRole;

public record WorkspaceResponse(
        UUID id,
        String name,
        String slug,
        WorkspaceRole myRole,
        Instant createdAt
) {
    public static WorkspaceResponse of(Workspace workspace, WorkspaceRole myRole) {
        return new WorkspaceResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getSlug(),
                myRole,
                workspace.getCreatedAt()
        );
    }
}