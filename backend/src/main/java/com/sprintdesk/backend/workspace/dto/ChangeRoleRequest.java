package com.sprintdesk.backend.workspace.dto;

import com.sprintdesk.backend.workspace.WorkspaceRole;

import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(

        @NotNull(message = "Role is required")
        WorkspaceRole role
) {
}