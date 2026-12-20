package com.locaflix.server.domain;

import java.util.Locale;

public enum SsoProvider {
    GOOGLE("Google", "https://accounts.google.com", "https://www.googleapis.com/oauth2/v3/certs", "https://accounts.google.com/o/oauth2/v2/auth"),
    MICROSOFT("Microsoft", "https://login.microsoftonline.com/common/v2.0", "https://login.microsoftonline.com/common/discovery/v2.0/keys", "https://login.microsoftonline.com/common/oauth2/v2.0/authorize"),
    APPLE("Apple", "https://appleid.apple.com", "https://appleid.apple.com/auth/keys", "https://appleid.apple.com/auth/authorize");

    private final String displayName;
    private final String defaultIssuerUri;
    private final String defaultJwksUri;
    private final String defaultAuthorizationEndpoint;

    SsoProvider(
            final String displayName,
            final String defaultIssuerUri,
            final String defaultJwksUri,
            final String defaultAuthorizationEndpoint) {
        this.displayName = displayName;
        this.defaultIssuerUri = defaultIssuerUri;
        this.defaultJwksUri = defaultJwksUri;
        this.defaultAuthorizationEndpoint = defaultAuthorizationEndpoint;
    }

    public String displayName() {
        return displayName;
    }

    public String defaultIssuerUri() {
        return defaultIssuerUri;
    }

    public String defaultJwksUri() {
        return defaultJwksUri;
    }

    public String defaultAuthorizationEndpoint() {
        return defaultAuthorizationEndpoint;
    }

    public static SsoProvider fromString(final String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("SSO provider must not be blank.");
        }
        try {
            return SsoProvider.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException _) {
            throw new IllegalArgumentException("Unsupported SSO provider: " + raw);
        }
    }
}
