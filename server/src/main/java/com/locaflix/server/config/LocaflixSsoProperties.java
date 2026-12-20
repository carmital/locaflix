package com.locaflix.server.config;

import com.locaflix.server.domain.SsoProvider;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;

@RecordBuilder
@ConfigurationProperties(prefix = "locaflix.sso")
public record LocaflixSsoProperties(
        ProviderConfig google,
        ProviderConfig microsoft,
        ProviderConfig apple
) {
    public LocaflixSsoProperties {
        google = google != null ? google : ProviderConfig.disabled(SsoProvider.GOOGLE);
        microsoft = microsoft != null ? microsoft : ProviderConfig.disabled(SsoProvider.MICROSOFT);
        apple = apple != null ? apple : ProviderConfig.disabled(SsoProvider.APPLE);
    }

    public ProviderConfig configFor(final SsoProvider provider) {
        return switch (provider) {
            case GOOGLE -> google;
            case MICROSOFT -> microsoft;
            case APPLE -> apple;
        };
    }

    @RecordBuilder
    public record ProviderConfig(
            boolean enabled,
            String clientId,
            String issuerUri,
            String jwksUri,
            String authorizationEndpoint
    ) {
        public ProviderConfig {
            clientId = clientId != null ? clientId.trim() : "";
            issuerUri = issuerUri != null ? issuerUri.trim() : "";
            jwksUri = jwksUri != null ? jwksUri.trim() : "";
            authorizationEndpoint = authorizationEndpoint != null ? authorizationEndpoint.trim() : "";
        }

        public boolean isConfiguredAndEnabled() {
            return enabled && !clientId.isBlank();
        }

        public String effectiveIssuerUri(final SsoProvider provider) {
            return issuerUri.isBlank() ? provider.defaultIssuerUri() : issuerUri;
        }

        public String effectiveJwksUri(final SsoProvider provider) {
            return jwksUri.isBlank() ? provider.defaultJwksUri() : jwksUri;
        }

        public String effectiveAuthorizationEndpoint(final SsoProvider provider) {
            return authorizationEndpoint.isBlank()
                    ? provider.defaultAuthorizationEndpoint()
                    : authorizationEndpoint;
        }

        public static ProviderConfig disabled(final SsoProvider provider) {
            return new ProviderConfig(
                    false,
                    "",
                    provider.defaultIssuerUri(),
                    provider.defaultJwksUri(),
                    provider.defaultAuthorizationEndpoint());
        }
    }
}
