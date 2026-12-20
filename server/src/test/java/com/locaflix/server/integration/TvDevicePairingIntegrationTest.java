package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.DeviceActivateRequest;
import com.locaflix.server.dto.DeviceActivateResponse;
import com.locaflix.server.dto.DeviceCodeRequest;
import com.locaflix.server.dto.DeviceCodeResponse;
import com.locaflix.server.dto.DevicePollRequest;
import com.locaflix.server.dto.DevicePollResponse;
import com.locaflix.server.dto.LoginRequest;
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
class TvDevicePairingIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("tv-pairing-integration.db");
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
    void shouldCompleteFullTvQrPinPairingLifecycleAndPreventReplay_whenApprovedByAuthenticatedMobileUser() {
        // Given
        final RestClient tvClient = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // 1. Apple TV initiates pairing (no auth needed)
        final DeviceCodeResponse deviceCode = tvClient.post()
                .uri("/api/v1/auth/device-code")
                .body(new DeviceCodeRequest("APPLE_TV", "Living Room Apple TV"))
                .retrieve()
                .body(DeviceCodeResponse.class);
        assertThat(deviceCode).isNotNull();
        assertThat(deviceCode.userCode()).matches("^\\d{3}-\\d{3}$");

        // 2. Apple TV polls before approval -> 202 Accepted (PENDING)
        final ResponseEntity<DevicePollResponse> pendingPoll = tvClient.post()
                .uri("/api/v1/auth/device-poll")
                .body(new DevicePollRequest(deviceCode.deviceCode()))
                .retrieve()
                .toEntity(DevicePollResponse.class);

        // 3. Unauthenticated activation attempt -> 401 Unauthorized
        final ResponseEntity<String> unauthActivate = tvClient.post()
                .uri("/api/v1/auth/device-activate")
                .body(new DeviceActivateRequest(deviceCode.userCode()))
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // 4. Mobile user logs in and activates the TV's 6-digit PIN (testing compact 6-digit form without dash)
        final AuthTokenResponse mobileLogin = tvClient.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(mobileLogin).isNotNull();

        final DeviceActivateResponse activation = tvClient.post()
                .uri("/api/v1/auth/device-activate")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + mobileLogin.accessToken())
                .body(new DeviceActivateRequest(deviceCode.userCode().replace("-", "")))
                .retrieve()
                .body(DeviceActivateResponse.class);

        // 5. Apple TV polls again -> 200 OK (APPROVED + TV JWT + LAN/WAN URLs)
        final ResponseEntity<DevicePollResponse> approvedPoll = tvClient.post()
                .uri("/api/v1/auth/device-poll")
                .body(new DevicePollRequest(deviceCode.deviceCode()))
                .retrieve()
                .toEntity(DevicePollResponse.class);
        assertThat(approvedPoll.getBody()).isNotNull();

        // 6. Apple TV uses its newly issued JWT to call /api/v1/auth/me
        final UserProfileDto tvMe = tvClient.get()
                .uri("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedPoll.getBody().accessToken())
                .retrieve()
                .body(UserProfileDto.class);

        // 7. Replay poll with already-consumed deviceCode -> 404 Not Found
        final ResponseEntity<String> replayPoll = tvClient.post()
                .uri("/api/v1/auth/device-poll")
                .body(new DevicePollRequest(deviceCode.deviceCode()))
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // Then
        assertThat(pendingPoll.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(pendingPoll.getBody()).isNotNull();
        assertThat(pendingPoll.getBody().status()).isEqualTo("PENDING");
        assertThat(unauthActivate.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(activation).isNotNull();
        assertThat(activation.pairedDeviceName()).isEqualTo("Living Room Apple TV");
        assertThat(activation.clientPlatform()).isEqualTo(ClientPlatform.APPLE_TV);

        assertThat(approvedPoll.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(approvedPoll.getBody().status()).isEqualTo("APPROVED");
        assertThat(approvedPoll.getBody().localServerUrl()).isEqualTo("http://192.168.1.50:8080");
        assertThat(approvedPoll.getBody().remoteServerUrl()).isEqualTo("https://stream.locaflix.test");

        assertThat(tvMe).isNotNull();
        assertThat(tvMe.username()).isEqualTo("admin");
        assertThat(replayPoll.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
