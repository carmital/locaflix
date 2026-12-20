package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.RefreshTokenRequest;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.security.LoginRateLimitFilter;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthenticationIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("auth-integration.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private LoginRateLimitFilter loginRateLimitFilter;

    @BeforeEach
    void resetRateLimits() {
        loginRateLimitFilter.reset();
    }

    @Test
    void shouldAuthenticateRefreshAndProtectEndpoints_whenUsingStatelessJwtAuth() {
        // Given
        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // 1. Unauthenticated protected endpoint -> 401 Unauthorized
        final ResponseEntity<String> unauthenticated = client.get()
                .uri("/api/v1/library/sections")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // 2. Valid login with bootstrapped admin
        final AuthTokenResponse loginResponse = client.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);

        assertThat(loginResponse).isNotNull();

        // 3. Authenticated /auth/me with Bearer JWT
        final UserProfileDto profile = client.get()
                .uri("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginResponse.accessToken())
                .retrieve()
                .body(UserProfileDto.class);

        // 4. Refresh token rotation
        final AuthTokenResponse refreshed = client.post()
                .uri("/api/v1/auth/refresh")
                .body(new RefreshTokenRequest(loginResponse.refreshToken()))
                .retrieve()
                .body(AuthTokenResponse.class);

        // Then
        assertThat(unauthenticated.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(profile).isNotNull();
        assertThat(profile.username()).isEqualTo("admin");
        assertThat(profile.role()).isEqualTo("ADMIN");
        assertThat(refreshed).isNotNull();
        assertThat(refreshed.accessToken()).isNotBlank();
    }

    @Test
    void shouldReturn401OnBadCredentialsAnd429WhenLoginRateLimitExceeded_whenBruteForcingLogin() {
        // Given (application-test.yml configures login-rate-limit-max-attempts: 5)
        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // When: 5 invalid login attempts -> 401
        for (int i = 0; i < 5; i++) {
            final ResponseEntity<String> attempt = client.post()
                    .uri("/api/v1/auth/login")
                    .header("X-Forwarded-For", "203.0.113.55")
                    .body(new LoginRequest("admin", "wrong-password"))
                    .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));
            assertThat(attempt.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        // 6th attempt -> 429 Too Many Requests
        final ResponseEntity<String> rateLimited = client.post()
                .uri("/api/v1/auth/login")
                .header("X-Forwarded-For", "203.0.113.55")
                .body(new LoginRequest("admin", "test-admin-password"))
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        // Then
        assertThat(rateLimited.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(rateLimited.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
    }
}
