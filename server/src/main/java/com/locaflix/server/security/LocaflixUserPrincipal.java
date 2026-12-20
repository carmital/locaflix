package com.locaflix.server.security;

import java.util.Objects;

public record LocaflixUserPrincipal(
        Long userId,
        String username,
        String displayName,
        String role
) {
    public LocaflixUserPrincipal {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(role, "role must not be null");
    }
}
