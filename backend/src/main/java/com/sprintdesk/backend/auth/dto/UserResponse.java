package com.sprintdesk.backend.auth.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.user.User;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        boolean emailVerified,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }
}