package com.locaflix.server.service;

import com.locaflix.server.dto.UserProfileDto;
import java.util.Objects;

public sealed interface DevicePollOutcome
        permits DevicePollOutcome.Pending, DevicePollOutcome.Approved, DevicePollOutcome.Expired {

    record Pending() implements DevicePollOutcome {}

    record Approved(
            String accessToken,
            String refreshToken,
            long expiresInSeconds,
            UserProfileDto user,
            String localServerUrl,
            String remoteServerUrl
    ) implements DevicePollOutcome {
        public Approved {
            Objects.requireNonNull(accessToken, "accessToken must not be null");
            Objects.requireNonNull(refreshToken, "refreshToken must not be null");
            Objects.requireNonNull(user, "user must not be null");
        }
    }

    record Expired(String reason) implements DevicePollOutcome {
        public Expired {
            Objects.requireNonNull(reason, "reason must not be null");
        }
    }
}
