package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.DevicePairingCode;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.DeviceCodeRequest;
import com.locaflix.server.dto.DeviceCodeResponse;
import com.locaflix.server.dto.UserProfileDtoBuilder;
import com.locaflix.server.exception.DevicePairingExpiredException;
import com.locaflix.server.repository.DevicePairingCodeRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import com.locaflix.server.service.AuthService;
import com.locaflix.server.service.DevicePairingService;
import com.locaflix.server.service.DevicePollOutcome;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DevicePairingServiceTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-19T20:00:00Z");

    @Mock
    private DevicePairingCodeRepository pairingCodeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JwtTokenProvider jwtTokenProvider;
    @Mock
    private AuthService authService;

    private DevicePairingService service;

    @BeforeEach
    void setUp() {
        final LocaflixSecurityProperties props = new LocaflixSecurityProperties(
                "pairing-test-secret-key-at-least-32-bytes-long",
                3600L, 604800L, 14400L, 5, 60L,
                "admin", "pass", "Admin",
                "http://192.168.1.50:8080", "https://stream.locaflix.test",
                List.of(), List.of());
        service = new DevicePairingService(
                pairingCodeRepository, userRepository, jwtTokenProvider, authService,
                props, Clock.fixed(BASE_TIME, ZoneOffset.UTC));
    }

    @Test
    void shouldGenerateSixDigitPinAndQrPayload_whenInitiatingPairing() {
        // Given
        when(pairingCodeRepository.findByUserCode(any())).thenReturn(Optional.empty());

        // When
        final DeviceCodeResponse response = service.initiatePairing(
                new DeviceCodeRequest("APPLE_TV", "Living Room Apple TV"));

        // Then
        assertThat(response.userCode()).matches("^\\d{3}-\\d{3}$");
        assertThat(response.deviceCode()).hasSizeGreaterThanOrEqualTo(32);
        assertThat(response.qrPayload()).isEqualTo("locaflix://pair?code=" + response.userCode().replace("-", ""));
        assertThat(response.expiresInSeconds()).isEqualTo(DevicePairingService.PAIRING_TTL_SECONDS);
        verify(pairingCodeRepository).save(any(DevicePairingCode.class));
    }

    @Test
    void shouldNormalizePinAndRejectExpiredPairingCode_whenActivating() {
        // Given
        final DevicePairingCode expired = new DevicePairingCode(
                "dev-1", "842-910", ClientPlatform.ANDROID_TV, "Shield TV", BASE_TIME.minusSeconds(1));
        when(pairingCodeRepository.findByUserCode("842-910")).thenReturn(Optional.of(expired));

        // When / Then
        assertThat(DevicePairingService.normalizeUserCode("842910")).isEqualTo("842-910");
        assertThatThrownBy(() -> service.activateDevice(1L, "842 910"))
                .isInstanceOf(DevicePairingExpiredException.class);
        verify(pairingCodeRepository).delete(expired);
    }

    @Test
    void shouldIssueTokensAndDeleteCodeOnSingleUseConsumption_whenPollingApprovedCode() {
        // Given
        final User user = new User("tal", "hash", "Tal", User.ROLE_ADMIN);
        user.setId(1L);
        final DevicePairingCode approved = new DevicePairingCode(
                "dev-secret", "842-910", ClientPlatform.APPLE_TV, "Bedroom Apple TV", BASE_TIME.plusSeconds(120));
        approved.approveBy(user);

        when(pairingCodeRepository.findByDeviceCode("dev-secret")).thenReturn(Optional.of(approved));
        when(jwtTokenProvider.generateAccessToken(any(), anyLong())).thenReturn("tv-jwt");
        when(jwtTokenProvider.generateRefreshToken(user)).thenReturn("tv-refresh");
        when(authService.toProfileDto(user)).thenReturn(UserProfileDtoBuilder.builder()
                .id(1L).username("tal").displayName("Tal").role("ADMIN").build());

        // When
        final DevicePollOutcome outcome = service.pollPairing("dev-secret");

        // Then
        assertThat(outcome).isInstanceOf(DevicePollOutcome.Approved.class);
        final var approvedOutcome = (DevicePollOutcome.Approved) outcome;
        assertThat(approvedOutcome.accessToken()).isEqualTo("tv-jwt");
        assertThat(approvedOutcome.localServerUrl()).isEqualTo("http://192.168.1.50:8080");
        assertThat(approvedOutcome.remoteServerUrl()).isEqualTo("https://stream.locaflix.test");
        verify(pairingCodeRepository).delete(approved);
    }
}
