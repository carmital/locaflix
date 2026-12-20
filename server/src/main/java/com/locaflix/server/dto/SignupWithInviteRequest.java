package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RecordBuilder
public record SignupWithInviteRequest(
        @NotBlank(message = "inviteToken is required")
        String inviteToken,
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 64, message = "username must be between 3 and 64 characters")
        String username,
        @NotBlank(message = "displayName is required")
        @Size(min = 1, max = 120, message = "displayName must be between 1 and 120 characters")
        String displayName,
        String password,
        String email,
        String ssoProvider,
        String ssoIdToken
) {}
