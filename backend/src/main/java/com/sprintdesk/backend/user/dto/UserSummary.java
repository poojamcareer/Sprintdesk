package com.sprintdesk.backend.user.dto;

import java.util.UUID;

import com.sprintdesk.backend.user.User;

public record UserSummary(UUID id, String fullName, String email) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail());
    }
}