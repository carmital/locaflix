package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixNetworkProperties;
import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.ServerSetting;
import com.locaflix.server.dto.AdminCacheClearResponse;
import com.locaflix.server.dto.AdminServerConfigDto;
import com.locaflix.server.dto.AdminServerConfigUpdateRequest;
import com.locaflix.server.dto.AdminServerConfigUpdateRequestBuilder;
import com.locaflix.server.dto.AdminSystemInfoDto;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.ServerSettingRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.AdminConfigService;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.TranscodingService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminConfigServiceTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-12-20T18:00:00Z");

    @TempDir
    private Path tempDir;

    @Mock
    private ServerSettingRepository serverSettingRepository;

    @Mock
    private MediaItemRepository mediaItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HardwareEncoderDetector hardwareEncoderDetector;

    @Mock
    private TranscodingService transcodingService;

    private AdminConfigService service;

    @BeforeEach
    void setUp() {
        final LocaflixAppProperties appProps = new LocaflixAppProperties("0.1.0", "Locaflix Home");
        final LocaflixMediaProperties mediaProps = new LocaflixMediaProperties(
                List.of("./movies", "./series"),
                tempDir.toString(),
                4_194_304L,
                true,
                50,
                "super-secret-tmdb-key",
                "https://api.themoviedb.org/3");
        final LocaflixTranscodeProperties transcodeProps = new LocaflixTranscodeProperties(
                3.0, 60L, 15_000L, 15_000L, 4, "ffmpeg");
        final LocaflixNetworkProperties networkProps = new LocaflixNetworkProperties(
                true, "_locaflix._tcp.local.", "Locaflix");
        final LocaflixSecurityProperties securityProps = new LocaflixSecurityProperties(
                "0123456789012345678901234567890123456789",
                3600L,
                604_800L,
                14_400L,
                10,
                60L,
                "admin",
                "locaflix-admin",
                "Admin",
                "http://localhost:8080",
                "https://stream.example.com",
                List.of("http://localhost:5173"),
                List.of("http://192.168.*.*:*"));

        service = new AdminConfigService(
                appProps,
                mediaProps,
                transcodeProps,
                networkProps,
                securityProps,
                serverSettingRepository,
                mediaItemRepository,
                userRepository,
                hardwareEncoderDetector,
                transcodingService,
                Clock.fixed(FIXED_TIME, ZoneOffset.UTC));
    }

    @Test
    void shouldReturnStartupDefaultsAndMaskSecrets_whenNoPersistedOverridesExist() {
        // Given
        when(serverSettingRepository.findAll()).thenReturn(List.of());

        // When
        final AdminServerConfigDto config = service.getEffectiveConfig();

        // Then
        assertThat(config.serverName()).isEqualTo("Locaflix Home");
        assertThat(config.libraryPaths()).containsExactly("./movies", "./series");
        assertThat(config.tmdbConfigured()).isTrue();
        assertThat(config.jwtSecretMasked()).isEqualTo(AdminConfigService.MASKED_SECRET);
        assertThat(config.hasPersistedOverrides()).isFalse();
        assertThat(config.hardwareAccelerationMode()).isEqualTo("auto");
    }

    @Test
    void shouldPersistValidatedUpdatesAndOverlayOverrides_whenAdminUpdatesConfig() {
        // Given
        final AdminServerConfigUpdateRequest req = AdminServerConfigUpdateRequestBuilder.builder(validRequest())
                .serverName("Theater NAS")
                .hardwareAccelerationMode("h264_nvenc")
                .idleTimeoutSeconds(120L)
                .build();
        when(serverSettingRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        final AdminServerConfigDto updated = service.updateConfig(req, "admin");

        // Then
        verify(serverSettingRepository).saveAll(anyList());
        assertThat(updated.serverName()).isEqualTo("Theater NAS");
        assertThat(updated.hardwareAccelerationMode()).isEqualTo("h264_nvenc");
        assertThat(updated.idleTimeoutSeconds()).isEqualTo(120L);
        assertThat(updated.hasPersistedOverrides()).isTrue();
        assertThat(updated.lastUpdatedBy()).isEqualTo("admin");
        assertThat(updated.lastUpdatedAt()).isEqualTo(FIXED_TIME);
    }

    @Test
    void shouldRejectPathTraversalAndUnsupportedHwAccel_whenValidationFails() {
        // Given
        final AdminServerConfigUpdateRequest traversalReq = AdminServerConfigUpdateRequestBuilder.builder(validRequest())
                .libraryPaths(List.of("../etc/passwd"))
                .build();
        final AdminServerConfigUpdateRequest badHwReq = AdminServerConfigUpdateRequestBuilder.builder(validRequest())
                .hardwareAccelerationMode("invalid_encoder")
                .build();

        // When / Then
        assertThatThrownBy(() -> service.updateConfig(traversalReq, "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Path traversal");

        assertThatThrownBy(() -> service.updateConfig(badHwReq, "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported hardwareAccelerationMode");
    }

    @Test
    void shouldResetOverridesAndClearScratchCacheSafely_whenRequested() throws Exception {
        // Given
        final Path artworkDir = Files.createDirectories(tempDir.resolve("artwork"));
        Files.write(artworkDir.resolve("media-1-poster.jpg"), new byte[]{1, 2, 3, 4, 5});
        final Path storyboardsDir = Files.createDirectories(tempDir.resolve("storyboards"));
        Files.write(storyboardsDir.resolve("media-1-storyboard.jpg"), new byte[]{6, 7, 8});
        when(serverSettingRepository.findAll()).thenReturn(List.of(
                new ServerSetting("app.serverName", "Custom", "admin", FIXED_TIME)));
        when(mediaItemRepository.count()).thenReturn(11L);
        when(userRepository.count()).thenReturn(2L);
        when(hardwareEncoderDetector.detectBestH264Encoder()).thenReturn("libx264");
        when(transcodingService.activeSessionCount()).thenReturn(1);

        // When
        final AdminSystemInfoDto infoBefore = service.getSystemInfo();
        final AdminCacheClearResponse cleared = service.clearScratchCache("admin");
        final AdminServerConfigDto afterReset = service.resetConfig("admin");

        // Then
        assertThat(infoBefore.artworkCacheBytesUsed()).isEqualTo(5L);
        assertThat(infoBefore.storyboardCacheBytesUsed()).isEqualTo(3L);
        assertThat(infoBefore.totalMediaItems()).isEqualTo(11L);
        assertThat(infoBefore.activeEncoder()).isEqualTo("libx264");
        assertThat(cleared.deletedFiles()).isEqualTo(2);
        assertThat(cleared.reclaimedBytes()).isEqualTo(8L);
        verify(serverSettingRepository).deleteAll();
        assertThat(afterReset.hasPersistedOverrides()).isFalse();
        assertThat(afterReset.serverName()).isEqualTo("Locaflix Home");
    }

    private AdminServerConfigUpdateRequest validRequest() {
        return AdminServerConfigUpdateRequestBuilder.builder()
                .serverName("Locaflix Home")
                .libraryPaths(List.of("./movies"))
                .scratchDir(tempDir.toString())
                .directPlayChunkBytes(4_194_304L)
                .watchEnabled(true)
                .scanBatchSize(50)
                .tmdbBaseUrl("https://api.themoviedb.org/3")
                .ffmpegBinary("ffmpeg")
                .hardwareAccelerationMode("auto")
                .segmentDurationSeconds(3.0)
                .idleTimeoutSeconds(60L)
                .segmentWaitTimeoutMs(15_000L)
                .seekAheadThresholdSegments(4)
                .mdnsEnabled(true)
                .mdnsServiceName("Locaflix")
                .localServerUrl("http://localhost:8080")
                .remoteServerUrl("https://stream.example.com")
                .allowedOrigins(List.of("http://localhost:5173"))
                .jwtExpirationSeconds(3600L)
                .refreshExpirationSeconds(604_800L)
                .streamTokenExpirationSeconds(14_400L)
                .loginRateLimitMaxAttempts(10)
                .loginRateLimitWindowSeconds(60L)
                .build();
    }
}
