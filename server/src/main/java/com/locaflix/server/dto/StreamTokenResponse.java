package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.Objects;

@RecordBuilder
public record StreamTokenResponse(
        String streamToken,
        Instant expiresAt
) {
    public StreamTokenResponse {
        Objects.requireNonNull(streamToken, "streamToken must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }
}
