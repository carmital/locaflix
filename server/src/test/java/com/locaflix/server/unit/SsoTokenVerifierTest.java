package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixSsoProperties;
import com.locaflix.server.domain.SsoProvider;
import com.locaflix.server.security.JwkKeyProvider;
import com.locaflix.server.security.SsoTokenVerificationResult;
import com.locaflix.server.security.SsoTokenVerifier;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SsoTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static KeyPair trustedKeyPair;
    private static KeyPair untrustedKeyPair;

    @BeforeAll
    static void generateRsaKeys() throws Exception {
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        trustedKeyPair = generator.generateKeyPair();
        untrustedKeyPair = generator.generateKeyPair();
    }

    @Test
    void shouldVerifyValidIdTokens_forGoogleMicrosoftAndApple() {
        // Given
        final SsoTokenVerifier verifier = buildVerifier(true);

        final String googleJwt = buildToken(
                trustedKeyPair,
                "kid-google",
                "https://accounts.google.com",
                "google-client-id",
                "google-sub-1",
                "alice@gmail.com",
                "Alice Google",
                NOW.plusSeconds(300));

        final String microsoftJwt = buildToken(
                trustedKeyPair,
                "kid-ms",
                "https://login.microsoftonline.com/9188040d-6c67-4c5b-b112-36a304b66dad/v2.0",
                "ms-client-id",
                "ms-sub-1",
                "bob@outlook.com",
                "Bob Microsoft",
                NOW.plusSeconds(300));

        final String appleJwt = buildToken(
                trustedKeyPair,
                "kid-apple",
                "https://appleid.apple.com",
                "apple-client-id",
                "apple-sub-1",
                "carol@icloud.com",
                "Carol Apple",
                NOW.plusSeconds(300));

        // When
        final SsoTokenVerificationResult googleResult = verifier.verify(SsoProvider.GOOGLE, googleJwt);
        final SsoTokenVerificationResult msResult = verifier.verify(SsoProvider.MICROSOFT, microsoftJwt);
        final SsoTokenVerificationResult appleResult = verifier.verify(SsoProvider.APPLE, appleJwt);

        // Then
        assertThat(googleResult).isInstanceOf(SsoTokenVerificationResult.Verified.class);
        assertThat(((SsoTokenVerificationResult.Verified) googleResult).email()).isEqualTo("alice@gmail.com");

        assertThat(msResult).isInstanceOf(SsoTokenVerificationResult.Verified.class);
        assertThat(((SsoTokenVerificationResult.Verified) msResult).subject()).isEqualTo("ms-sub-1");

        assertThat(appleResult).isInstanceOf(SsoTokenVerificationResult.Verified.class);
        assertThat(((SsoTokenVerificationResult.Verified) appleResult).displayName()).isEqualTo("Carol Apple");
    }

    @Test
    void shouldRejectExpiredWrongAudienceAndTamperedTokens() {
        // Given
        final SsoTokenVerifier verifier = buildVerifier(true);

        final String expiredJwt = buildToken(
                trustedKeyPair,
                "kid-google",
                "https://accounts.google.com",
                "google-client-id",
                "sub-1",
                "alice@gmail.com",
                "Alice",
                NOW.minusSeconds(60));

        final String wrongAudienceJwt = buildToken(
                trustedKeyPair,
                "kid-google",
                "https://accounts.google.com",
                "some-other-app-client-id",
                "sub-1",
                "alice@gmail.com",
                "Alice",
                NOW.plusSeconds(300));

        final String untrustedSignatureJwt = buildToken(
                untrustedKeyPair,
                "kid-google",
                "https://accounts.google.com",
                "google-client-id",
                "sub-1",
                "alice@gmail.com",
                "Alice",
                NOW.plusSeconds(300));

        // When & Then
        assertThat(verifier.verify(SsoProvider.GOOGLE, expiredJwt))
                .isInstanceOf(SsoTokenVerificationResult.Rejected.class);
        assertThat(verifier.verify(SsoProvider.GOOGLE, wrongAudienceJwt))
                .isInstanceOf(SsoTokenVerificationResult.Rejected.class);
        assertThat(verifier.verify(SsoProvider.GOOGLE, untrustedSignatureJwt))
                .isInstanceOf(SsoTokenVerificationResult.Rejected.class);
    }

    @Test
    void shouldRejectToken_whenProviderIsDisabled() {
        // Given
        final SsoTokenVerifier verifier = buildVerifier(false);
        final String token = buildToken(
                trustedKeyPair,
                "kid-google",
                "https://accounts.google.com",
                "google-client-id",
                "sub-1",
                "alice@gmail.com",
                "Alice",
                NOW.plusSeconds(300));

        // When
        final SsoTokenVerificationResult result = verifier.verify(SsoProvider.GOOGLE, token);

        // Then
        assertThat(result).isInstanceOf(SsoTokenVerificationResult.Rejected.class);
        assertThat(((SsoTokenVerificationResult.Rejected) result).reason()).contains("not enabled");
    }

    private static SsoTokenVerifier buildVerifier(final boolean enabled) {
        final LocaflixSsoProperties props = new LocaflixSsoProperties(
                new LocaflixSsoProperties.ProviderConfig(enabled, "google-client-id", "", "", ""),
                new LocaflixSsoProperties.ProviderConfig(enabled, "ms-client-id", "", "", ""),
                new LocaflixSsoProperties.ProviderConfig(enabled, "apple-client-id", "", "", ""));
        final JwkKeyProvider keyProvider = (provider, uri, kid) -> Optional.of(trustedKeyPair.getPublic());
        return new SsoTokenVerifier(props, keyProvider, FIXED_CLOCK);
    }

    private static String buildToken(
            final KeyPair kp,
            final String kid,
            final String issuer,
            final String audience,
            final String subject,
            final String email,
            final String name,
            final Instant expiration) {
        return Jwts.builder()
                .header().keyId(kid).and()
                .issuer(issuer)
                .audience().add(audience).and()
                .subject(subject)
                .claim("email", email)
                .claim("name", name)
                .issuedAt(Date.from(NOW.minusSeconds(10)))
                .expiration(Date.from(expiration))
                .signWith(kp.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }
}
