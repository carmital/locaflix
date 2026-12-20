package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotBlank;

@RecordBuilder
public record SsoCallbackRequest(
        @NotBlank(message = "provider is required")
        String provider,
        @NotBlank(message = "idToken is required")
        String idToken
) {}
