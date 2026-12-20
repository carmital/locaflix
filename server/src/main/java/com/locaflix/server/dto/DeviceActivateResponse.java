package com.locaflix.server.dto;

import com.locaflix.server.domain.ClientPlatform;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.Objects;

@RecordBuilder
public record DeviceActivateResponse(
        String pairedDeviceName,
        ClientPlatform clientPlatform,
        Instant approvedAt
) {
    public DeviceActivateResponse {
        Objects.requireNonNull(pairedDeviceName, "pairedDeviceName must not be null");
        Objects.requireNonNull(clientPlatform, "clientPlatform must not be null");
        Objects.requireNonNull(approvedAt, "approvedAt must not be null");
    }
}
