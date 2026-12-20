package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.Objects;

@RecordBuilder
public record LinkedIdentityDto(
        String provider,
        String email,
        Instant linkedAt
) {
    public LinkedIdentityDto {
        Objects.requireNonNull(provider, "provider must not be null");
        Objects.requireNonNull(linkedAt, "linkedAt must not be null");
    }
}
