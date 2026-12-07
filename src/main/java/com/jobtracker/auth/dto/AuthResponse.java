package com.jobtracker.auth.dto;

import java.time.Instant;

public record AuthResponse(String accessToken, String tokenType, Instant expiresAt) {

    public static AuthResponse bearer(String token, Instant expiresAt) {
        return new AuthResponse(token, "Bearer", expiresAt);
    }
}
