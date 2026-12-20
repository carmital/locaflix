package com.locaflix.server.dto;

import com.locaflix.server.domain.User;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record UserProfileDto(
        Long id,
        String username,
        String displayName,
        String role,
        List<String> allowedContentScopes,
        String maxAgeRating
) {
    public UserProfileDto {
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(role, "role must not be null");
        allowedContentScopes = allowedContentScopes != null
                ? List.copyOf(allowedContentScopes)
                : List.of(User.SCOPE_MOVIES, User.SCOPE_TV_SHOWS, User.SCOPE_KIDS);
        maxAgeRating = (maxAgeRating != null && !maxAgeRating.isBlank())
                ? maxAgeRating
                : User.DEFAULT_MAX_AGE_RATING;
    }

    public UserProfileDto(
            final Long id,
            final String username,
            final String displayName,
            final String role) {
        this(
                id,
                username,
                displayName,
                role,
                List.of(User.SCOPE_MOVIES, User.SCOPE_TV_SHOWS, User.SCOPE_KIDS),
                User.DEFAULT_MAX_AGE_RATING);
    }
}
