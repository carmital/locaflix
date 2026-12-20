package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record DevicePollResponse(
        String status,
        String accessToken,
        String refreshToken,
        Long expiresInSeconds,
        UserProfileDto user,
        String localServerUrl,
        String remoteServerUrl
) {
    public DevicePollResponse {
        Objects.requireNonNull(status, "status must not be null");
    }
}
