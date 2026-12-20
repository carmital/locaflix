package com.locaflix.server.security;

import java.time.Instant;
import java.util.Objects;

public sealed interface StreamTokenValidationResult
        permits StreamTokenValidationResult.Valid, StreamTokenValidationResult.Invalid {

    record Valid(Long userId, Long mediaId, Instant expiresAt) implements StreamTokenValidationResult {
        public Valid {
            Objects.requireNonNull(userId, "userId must not be null");
            Objects.requireNonNull(mediaId, "mediaId must not be null");
            Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        }
    }

    record Invalid(String reason) implements StreamTokenValidationResult {
        public Invalid {
            Objects.requireNonNull(reason, "reason must not be null");
        }
    }
}
