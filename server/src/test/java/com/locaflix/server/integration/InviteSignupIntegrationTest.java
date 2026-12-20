package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.CreateInviteRequest;
import com.locaflix.server.dto.InviteDto;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.PublicInviteInfoDto;
import com.locaflix.server.dto.SignupWithInviteRequest;
import com.locaflix.server.security.LoginRateLimitFilter;
import java.nio.file.Path;
import java.util.List;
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
class InviteSignupIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("invite-signup-integration.db");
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
    void shouldCreateSingleUseInviteAllowGuestSignupAndExhaustOnSecondAttempt() {
        // Given
        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        final AuthTokenResponse adminLogin = client.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(adminLogin).isNotNull();

        // 1. Admin creates single-use Movies+Kids invite
        final InviteDto created = client.post()
                .uri("/api/v1/admin/invites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminLogin.accessToken())
                .body(new CreateInviteRequest("MEMBER", List.of("MOVIES", "KIDS"), "PG-13", 1, 48L, "Family guest"))
                .retrieve()
                .body(InviteDto.class);
        assertThat(created).isNotNull();
        assertThat(created.inviteToken()).isNotBlank();
        assertThat(created.shareUrl()).contains("/signup?invite=" + created.inviteToken());

        // 2. Public inspect returns pre-assigned scopes without auth
        final PublicInviteInfoDto publicInfo = client.get()
                .uri("/api/v1/auth/invites/{token}", created.inviteToken())
                .retrieve()
                .body(PublicInviteInfoDto.class);
        assertThat(publicInfo).isNotNull();
        assertThat(publicInfo.assignedRole()).isEqualTo("MEMBER");
        assertThat(publicInfo.allowedContentScopes()).containsExactlyInAnyOrder("MOVIES", "KIDS");

        // 3. Guest signs up -> receives JWT + assigned scopes
        final AuthTokenResponse guestSignup = client.post()
                .uri("/api/v1/auth/signup-with-invite")
                .body(new SignupWithInviteRequest(
                        created.inviteToken(), "danny", "Danny Guest", "super-secret-pass", "danny@example.com", null, null))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(guestSignup).isNotNull();
        assertThat(guestSignup.user().username()).isEqualTo("danny");
        assertThat(guestSignup.user().allowedContentScopes()).containsExactlyInAnyOrder("MOVIES", "KIDS");

        // 4. Second inspection of exhausted single-use invite -> 410 Gone
        final ResponseEntity<String> secondInspect = client.get()
                .uri("/api/v1/auth/invites/{token}", created.inviteToken())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));
        assertThat(secondInspect.getStatusCode()).isEqualTo(HttpStatus.GONE);

        // 5. Guest can also revoke check -> non-admin calling admin/invites gets 403 Forbidden
        final ResponseEntity<String> nonAdminCreate = client.post()
                .uri("/api/v1/admin/invites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + guestSignup.accessToken())
                .body(new CreateInviteRequest("MEMBER", List.of("MOVIES"), "ALL", 1, 24L, null))
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));
        assertThat(nonAdminCreate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
