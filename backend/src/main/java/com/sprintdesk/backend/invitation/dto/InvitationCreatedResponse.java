package com.sprintdesk.backend.invitation.dto;

/**
 * inviteToken is shown only once, here. Phase 7 replaces this with an email
 * and removes the field from the response.
 */
public record InvitationCreatedResponse(
        InvitationResponse invitation,
        String inviteToken
) {
}