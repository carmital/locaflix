package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.List;

@RecordBuilder
public record AdminUserDto(
        Long id,
        String username,
        String displayName,
        String email,
        String role,
        String status,
        List<String> allowedContentScopes,
        String maxAgeRating,
        List<LinkedIdentityDto> linkedIdentities,
        Instant createdAt
) {
    public AdminUserDto {
        allowedContentScopes = allowedContentScopes != null ? List.copyOf(allowedContentScopes) : List.of();
        linkedIdentities = linkedIdentities != null ? List.copyOf(linkedIdentities) : List.of();
    }
}
