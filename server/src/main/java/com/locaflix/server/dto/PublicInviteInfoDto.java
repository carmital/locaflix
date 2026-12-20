package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.List;

@RecordBuilder
public record PublicInviteInfoDto(
        String assignedRole,
        List<String> allowedContentScopes,
        String maxAgeRating,
        String note,
        Instant expiresAt,
        int remainingUses,
        List<SsoProviderDto> ssoProviders
) {
    public PublicInviteInfoDto {
        allowedContentScopes = allowedContentScopes != null ? List.copyOf(allowedContentScopes) : List.of();
        ssoProviders = ssoProviders != null ? List.copyOf(ssoProviders) : List.of();
    }
}
