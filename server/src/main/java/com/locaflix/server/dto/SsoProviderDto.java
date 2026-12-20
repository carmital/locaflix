package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record SsoProviderDto(
        String provider,
        String displayName,
        String clientId,
        String authorizationEndpoint,
        boolean enabled
) {
    public SsoProviderDto {
        Objects.requireNonNull(provider, "provider must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        clientId = clientId != null ? clientId : "";
        authorizationEndpoint = authorizationEndpoint != null ? authorizationEndpoint : "";
    }
}
