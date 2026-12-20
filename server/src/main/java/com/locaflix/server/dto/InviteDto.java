package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.List;

@RecordBuilder
public record InviteDto(
        Long id,
        String assignedRole,
        List<String> allowedContentScopes,
        String maxAgeRating,
        int maxUses,
        int usesCount,
        Instant expiresAt,
        Instant revokedAt,
        String note,
        String status,
        Instant createdAt,
        String inviteToken,
        String shareUrl
) {
    public InviteDto {
        allowedContentScopes = allowedContentScopes != null ? List.copyOf(allowedContentScopes) : List.of();
    }
}
