package com.sprintdesk.backend.auth;

import com.sprintdesk.backend.auth.dto.AuthResponse;

public record AuthResult(AuthResponse response, String refreshToken) {
}