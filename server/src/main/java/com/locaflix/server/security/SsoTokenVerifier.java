package com.locaflix.server.security;

import com.locaflix.server.config.LocaflixSsoProperties;
import com.locaflix.server.domain.SsoProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import java.security.Key;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SsoTokenVerifier {

    private final LocaflixSsoProperties ssoProperties;
    private final JwkKeyProvider jwkKeyProvider;
    private final Clock clock;

    public SsoTokenVerificationResult verify(final SsoProvider provider, final String idToken) {
        if (idToken == null || idToken.isBlank()) {
            return new SsoTokenVerificationResult.Rejected("ID token must not be blank.");
        }

        final LocaflixSsoProperties.ProviderConfig config = ssoProperties.configFor(provider);
        if (!config.isConfiguredAndEnabled()) {
            return new SsoTokenVerificationResult.Rejected(
                    provider.displayName() + " SSO is not enabled on this server.");
        }

        final String jwksUri = config.effectiveJwksUri(provider);
        final String expectedIssuer = config.effectiveIssuerUri(provider);
        final String expectedAudience = config.clientId();

        try {
            final Claims claims = Jwts.parser()
                    .clock(() -> Date.from(Instant.now(clock)))
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(final JwsHeader header) {
                            final String kid = header.getKeyId();
                            return jwkKeyProvider.resolvePublicKey(provider, jwksUri, kid)
                                    .orElseThrow(() -> new JwtException("Unknown JWKS key id: " + kid));
                        }
                    })
                    .build()
                    .parseSignedClaims(idToken)
                    .getPayload();

            if (!matchesIssuer(provider, claims.getIssuer(), expectedIssuer)) {
                return new SsoTokenVerificationResult.Rejected(
                        "Token issuer mismatch for " + provider.displayName());
            }

            final Set<String> audience = claims.getAudience();
            if (audience == null || !audience.contains(expectedAudience)) {
                return new SsoTokenVerificationResult.Rejected(
                        "Token audience does not match configured " + provider.displayName() + " client ID.");
            }

            final String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                return new SsoTokenVerificationResult.Rejected("Token subject claim is missing.");
            }

            final String email = claims.get("email", String.class);
            final String preferredName = claims.get("name", String.class);
            final String displayName = (preferredName != null && !preferredName.isBlank())
                    ? preferredName.trim()
                    : (email != null && !email.isBlank() ? email.trim() : subject);

            return new SsoTokenVerificationResult.Verified(
                    provider,
                    subject.trim(),
                    email != null ? email.trim().toLowerCase() : null,
                    displayName);
        } catch (final JwtException | IllegalArgumentException ex) {
            return new SsoTokenVerificationResult.Rejected(
                    "Invalid " + provider.displayName() + " ID token: " + ex.getMessage());
        }
    }

    private static boolean matchesIssuer(
            final SsoProvider provider,
            final String actualIssuer,
            final String expectedIssuer) {
        if (actualIssuer == null || actualIssuer.isBlank()) {
            return false;
        }
        if (actualIssuer.equals(expectedIssuer)) {
            return true;
        }
        // Google accepts both "https://accounts.google.com" and "accounts.google.com"
        if (provider == SsoProvider.GOOGLE && "accounts.google.com".equals(actualIssuer)) {
            return true;
        }
        // Microsoft multi-tenant tokens emit tenant-scoped v2.0 issuers
        if (provider == SsoProvider.MICROSOFT
                && actualIssuer.startsWith("https://login.microsoftonline.com/")
                && actualIssuer.endsWith("/v2.0")) {
            return true;
        }
        return false;
    }
}
