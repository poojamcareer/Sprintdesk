package com.sprintdesk.backend.invitation.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.invitation.Invitation;
import com.sprintdesk.backend.invitation.InvitationStatus;
import com.sprintdesk.backend.workspace.WorkspaceRole;

public record InvitationResponse(
        UUID id,
        String email,
        WorkspaceRole role,
        InvitationStatus status,
        Instant expiresAt,
        Instant createdAt
) {
    public static InvitationResponse from(Invitation invitation) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getEmail(),
                invitation.getRole(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                invitation.getCreatedAt()
        );
    }
}