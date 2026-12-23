package com.sprintdesk.backend.workspace.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record TransferOwnershipRequest(

        @NotNull(message = "newOwnerId is required")
        UUID newOwnerId
) {
}