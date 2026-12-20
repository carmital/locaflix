package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record UserProfileDto(
        Long id,
        String username,
        String displayName,
        String role
) {
    public UserProfileDto {
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(role, "role must not be null");
    }
}
