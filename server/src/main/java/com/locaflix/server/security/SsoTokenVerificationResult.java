package com.locaflix.server.security;

import com.locaflix.server.domain.SsoProvider;
import java.util.Objects;

public sealed interface SsoTokenVerificationResult
        permits SsoTokenVerificationResult.Verified, SsoTokenVerificationResult.Rejected {

    record Verified(
            SsoProvider provider,
            String subject,
            String email,
            String displayName
    ) implements SsoTokenVerificationResult {
        public Verified {
            Objects.requireNonNull(provider, "provider must not be null");
            Objects.requireNonNull(subject, "subject must not be null");
        }
    }

    record Rejected(String reason) implements SsoTokenVerificationResult {
        public Rejected {
            Objects.requireNonNull(reason, "reason must not be null");
        }
    }
}
