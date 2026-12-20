package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.User;
import com.locaflix.server.security.JwtTokenProvider;
import com.locaflix.server.security.TokenValidationResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-19T12:00:00Z");

    private static LocaflixSecurityProperties properties() {
        return new LocaflixSecurityProperties(
                "unit-test-secret-key-must-be-at-least-32-bytes-long",
                3600L,
                604800L,
                14400L,
                5,
                60L,
                "admin",
                "secret",
                "Admin",
                "http://localhost:8080",
                "https://stream.test",
                List.of(),
                List.of());
    }

    @Test
    void shouldGenerateAndValidateAccessAndRefreshTokens_whenValid() {
        // Given
        final JwtTokenProvider provider = new JwtTokenProvider(
                properties(), Clock.fixed(BASE_TIME, ZoneOffset.UTC));
        final User user = new User("tal", "hash", "Tal Carmi", User.ROLE_ADMIN);
        user.setId(42L);

        // When
        final String accessToken = provider.generateAccessToken(user);
        final String refreshToken = provider.generateRefreshToken(user);

        final TokenValidationResult accessResult = provider.validateAccessToken(accessToken);
        final TokenValidationResult refreshResult = provider.validateRefreshToken(refreshToken);
        final TokenValidationResult wrongTypeResult = provider.validateAccessToken(refreshToken);

        // Then
        assertThat(accessResult).isInstanceOf(TokenValidationResult.Valid.class);
        final var validAccess = (TokenValidationResult.Valid) accessResult;
        assertThat(validAccess.principal().userId()).isEqualTo(42L);
        assertThat(validAccess.principal().username()).isEqualTo("tal");
        assertThat(validAccess.principal().role()).isEqualTo(User.ROLE_ADMIN);

        assertThat(refreshResult).isInstanceOf(TokenValidationResult.Valid.class);
        assertThat(wrongTypeResult).isInstanceOf(TokenValidationResult.Invalid.class);
    }

    @Test
    void shouldRejectExpiredAndTamperedTokens_whenValidating() {
        // Given
        final LocaflixSecurityProperties props = properties();
        final JwtTokenProvider issuer = new JwtTokenProvider(props, Clock.fixed(BASE_TIME, ZoneOffset.UTC));
        final JwtTokenProvider futureVerifier = new JwtTokenProvider(
                props, Clock.fixed(BASE_TIME.plusSeconds(4000), ZoneOffset.UTC));
        final User user = new User("tal", "hash", "Tal", User.ROLE_USER);
        user.setId(7L);

        final String token = issuer.generateAccessToken(user);
        final String tampered = token.substring(0, token.length() - 4) + "XXXX";

        // When / Then
        assertThat(futureVerifier.validateAccessToken(token)).isInstanceOf(TokenValidationResult.Invalid.class);
        assertThat(issuer.validateAccessToken(tampered)).isInstanceOf(TokenValidationResult.Invalid.class);
        assertThat(issuer.validateAccessToken("not-a-jwt")).isInstanceOf(TokenValidationResult.Invalid.class);
    }
}
