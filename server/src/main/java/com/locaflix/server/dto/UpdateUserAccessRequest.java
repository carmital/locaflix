package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@RecordBuilder
public record UpdateUserAccessRequest(
        @NotBlank(message = "role is required")
        String role,
        @NotEmpty(message = "allowedContentScopes must include at least one scope")
        List<String> allowedContentScopes,
        String maxAgeRating
) {
    public UpdateUserAccessRequest {
        allowedContentScopes = allowedContentScopes != null ? List.copyOf(allowedContentScopes) : List.of();
    }
}
