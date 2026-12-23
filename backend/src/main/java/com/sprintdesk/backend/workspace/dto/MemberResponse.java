package com.sprintdesk.backend.workspace.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.workspace.WorkspaceMember;
import com.sprintdesk.backend.workspace.WorkspaceRole;

public record MemberResponse(
        UUID userId,
        String email,
        String fullName,
        WorkspaceRole role,
        Instant joinedAt
) {
    public static MemberResponse from(WorkspaceMember member) {
        return new MemberResponse(
                member.getUser().getId(),
                member.getUser().getEmail(),
                member.getUser().getFullName(),
                member.getRole(),
                member.getJoinedAt()
        );
    }
}