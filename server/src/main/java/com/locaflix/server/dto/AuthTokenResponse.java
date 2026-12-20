package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        UserProfileDto user
) {
    public AuthTokenResponse {
        Objects.requireNonNull(accessToken, "accessToken must not be null");
        Objects.requireNonNull(refreshToken, "refreshToken must not be null");
        Objects.requireNonNull(user, "user must not be null");
    }
}
