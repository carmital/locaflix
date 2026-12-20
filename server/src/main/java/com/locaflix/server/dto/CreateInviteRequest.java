package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@RecordBuilder
public record CreateInviteRequest(
        @NotBlank(message = "assignedRole is required")
        String assignedRole,
        @NotEmpty(message = "allowedContentScopes must include at least one scope")
        List<String> allowedContentScopes,
        String maxAgeRating,
        @Min(value = 1, message = "maxUses must be at least 1")
        @Max(value = 100, message = "maxUses must not exceed 100")
        Integer maxUses,
        @Min(value = 1, message = "expiresInHours must be at least 1")
        @Max(value = 720, message = "expiresInHours must not exceed 720")
        Long expiresInHours,
        String note
) {
    public CreateInviteRequest {
        allowedContentScopes = allowedContentScopes != null ? List.copyOf(allowedContentScopes) : List.of();
    }
}
