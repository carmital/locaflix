package com.locaflix.server.security;

import java.util.Objects;

public sealed interface TokenValidationResult
        permits TokenValidationResult.Valid, TokenValidationResult.Invalid {

    record Valid(LocaflixUserPrincipal principal, String tokenType) implements TokenValidationResult {
        public Valid {
            Objects.requireNonNull(principal, "principal must not be null");
            Objects.requireNonNull(tokenType, "tokenType must not be null");
        }
    }

    record Invalid(String reason) implements TokenValidationResult {
        public Invalid {
            Objects.requireNonNull(reason, "reason must not be null");
        }
    }
}
