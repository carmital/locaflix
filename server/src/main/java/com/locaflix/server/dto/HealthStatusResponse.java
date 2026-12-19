package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.Objects;

@RecordBuilder
public record HealthStatusResponse(
        String status,
        String serverName,
        String version,
        Instant serverTime,
        boolean virtualThreadsActive
) {
    public static final String STATUS_UP = "UP";

    public HealthStatusResponse {
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(serverName, "serverName must not be null");
        Objects.requireNonNull(version, "version must not be null");
        Objects.requireNonNull(serverTime, "serverTime must not be null");
    }
}
