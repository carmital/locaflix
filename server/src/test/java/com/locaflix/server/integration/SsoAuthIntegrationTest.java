package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.SsoProvider;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LinkedIdentityDto;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.SsoCallbackRequest;
import com.locaflix.server.dto.SsoProviderDto;
import com.locaflix.server.security.JwkKeyProvider;
import com.locaflix.server.security.LoginRateLimitFilter;
import io.jsonwebtoken.Jwts;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(SsoAuthIntegrationTest.TestJwkConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SsoAuthIntegrationTest {

    private static KeyPair ssoKeyPair;

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void initKeys() throws Exception {
        final KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        ssoKeyPair = gen.generateKeyPair();
    }

    @TestConfiguration
    static class TestJwkConfig {
        @Bean
        @Primary
        JwkKeyProvider testJwkKeyProvider() {
            return (provider, jwksUri, kid) -> Optional.of(ssoKeyPair.getPublic());
        }
    }

    @DynamicPropertySource
    static void configureProps(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("sso-integration.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
        registry.add("locaflix.sso.google.enabled", () -> "true");
        registry.add("locaflix.sso.google.client-id", () -> "test-google-client");
        registry.add("locaflix.sso.microsoft.enabled", () -> "true");
        registry.add("locaflix.sso.microsoft.client-id", () -> "test-ms-client");
        registry.add("locaflix.sso.apple.enabled", () -> "true");
        registry.add("locaflix.sso.apple.client-id", () -> "test-apple-client");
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
    void shouldListEnabledProvidersLinkGoogleIdentityAndAuthenticateViaSsoCallback() {
        // Given
        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // 1. Public provider discovery returns Google, Microsoft, Apple
        final List<SsoProviderDto> providers = client.get()
                .uri("/api/v1/auth/sso/providers")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        assertThat(providers).hasSize(3);
        assertThat(providers).extracting(SsoProviderDto::provider)
                .containsExactlyInAnyOrder("GOOGLE", "MICROSOFT", "APPLE");

        // 2. Admin signs in and links a Google OIDC identity
        final AuthTokenResponse adminLogin = client.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(adminLogin).isNotNull();

        final Instant now = Instant.now();
        final String googleIdToken = Jwts.builder()
                .header().keyId("test-kid").and()
                .issuer(SsoProvider.GOOGLE.defaultIssuerUri())
                .audience().add("test-google-client").and()
                .subject("google-admin-sub-999")
                .claim("email", "admin@locaflix.dev")
                .claim("name", "Locaflix Admin")
                .issuedAt(Date.from(now.minusSeconds(5)))
                .expiration(Date.from(now.plusSeconds(300)))
                .signWith(ssoKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();

        final LinkedIdentityDto linked = client.post()
                .uri("/api/v1/auth/sso/link")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminLogin.accessToken())
                .body(new SsoCallbackRequest("GOOGLE", googleIdToken))
                .retrieve()
                .body(LinkedIdentityDto.class);
        assertThat(linked).isNotNull();
        assertThat(linked.provider()).isEqualTo("GOOGLE");
        assertThat(linked.email()).isEqualTo("admin@locaflix.dev");

        // 3. Sign in directly via POST /api/v1/auth/sso/callback -> returns valid Locaflix JWT
        final AuthTokenResponse ssoAuth = client.post()
                .uri("/api/v1/auth/sso/callback")
                .body(new SsoCallbackRequest("GOOGLE", googleIdToken))
                .retrieve()
                .body(AuthTokenResponse.class);

        // Then
        assertThat(ssoAuth).isNotNull();
        assertThat(ssoAuth.accessToken()).isNotBlank();
        assertThat(ssoAuth.user().username()).isEqualTo("admin");
        assertThat(ssoAuth.user().role()).isEqualTo("ADMIN");
    }
}
