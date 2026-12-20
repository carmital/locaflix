package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.DeviceActivateRequest;
import com.locaflix.server.dto.DeviceCodeRequest;
import com.locaflix.server.dto.DeviceCodeResponse;
import com.locaflix.server.dto.DevicePollRequest;
import com.locaflix.server.dto.DevicePollResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.security.LoginRateLimitFilter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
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
class CrossPlatformContinuityIntegrationTest {

    private static final String HEADER_PLATFORM = "X-Locaflix-Client-Platform";
    private static final double DURATION_SECONDS = 6000.0;

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("five-platform-continuity.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private LoginRateLimitFilter loginRateLimitFilter;

    @BeforeEach
    void resetRateLimits() {
        loginRateLimitFilter.reset();
    }

    @Test
    void shouldMaintainSeamlessPlaybackContinuityAcrossIosAppleTvAndroidTvAndroidAndWeb() throws Exception {
        // Given: A 4K HDR10 HEVC MKV movie on disk
        final byte[] mkvPayload = new byte[512 * 1024];
        new Random(77L).nextBytes(mkvPayload);
        final Path mkvPath = Files.write(tempDir.resolve("Interstellar.2014.2160p.HEVC.mkv"), mkvPayload);

        final MediaItem movie = new MediaItem();
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Interstellar 4K");
        movie.setFilePath(mkvPath.toAbsolutePath().normalize().toString());
        movie.setFileSizeBytes(mkvPayload.length);
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.HDR10);
        movie.setAudioCodec("aac");
        movie.setAudioChannels(6);
        movie.setWidth(3840);
        movie.setHeight(2160);
        movie.setDurationSeconds(DURATION_SECONDS);
        movie.setBitrateBps(22_000_000L);
        movie.setReleaseYear(2014);
        final MediaItem savedMovie = mediaItemRepository.saveAndFlush(movie);

        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // Step 1: Pair APPLE_TV via 6-digit PIN approved by IOS
        final DeviceCodeResponse deviceCode = client.post()
                .uri("/api/v1/auth/device-code")
                .header(HEADER_PLATFORM, ClientPlatform.APPLE_TV.name())
                .body(new DeviceCodeRequest("APPLE_TV", "Living Room Apple TV 4K"))
                .retrieve()
                .body(DeviceCodeResponse.class);
        assertThat(deviceCode).isNotNull();

        final AuthTokenResponse iosLogin = client.post()
                .uri("/api/v1/auth/login")
                .header(HEADER_PLATFORM, ClientPlatform.IOS.name())
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(iosLogin).isNotNull();

        client.post()
                .uri("/api/v1/auth/device-activate")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                .header(HEADER_PLATFORM, ClientPlatform.IOS.name())
                .body(new DeviceActivateRequest(deviceCode.userCode()))
                .retrieve()
                .toBodilessEntity();

        final DevicePollResponse appleTvAuth = client.post()
                .uri("/api/v1/auth/device-poll")
                .header(HEADER_PLATFORM, ClientPlatform.APPLE_TV.name())
                .body(new DevicePollRequest(deviceCode.deviceCode()))
                .retrieve()
                .body(DevicePollResponse.class);
        assertThat(appleTvAuth).isNotNull();
        assertThat(appleTvAuth.status()).isEqualTo("APPROVED");
        final String appleTvToken = appleTvAuth.accessToken();

        // Step 2: Start 4K HEVC MKV on APPLE_TV -> assert DIRECT_STREAM_REMUX fMP4 HLS & pause at 25:00 (1500s)
        final MediaItemDto appleTvDetail = client.get()
                .uri("/api/v1/media/{id}", savedMovie.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + appleTvToken)
                .header(HEADER_PLATFORM, ClientPlatform.APPLE_TV.name())
                .retrieve()
                .body(MediaItemDto.class);
        assertThat(appleTvDetail).isNotNull();
        assertThat(appleTvDetail.streamingMode().name()).isEqualTo("DIRECT_STREAM_REMUX");
        assertThat(appleTvDetail.streamUrl()).contains("/hls/master.m3u8");

        final PlaybackProgressDto appleTvPause = client.post()
                .uri("/api/v1/playback/progress")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + appleTvToken)
                .header(HEADER_PLATFORM, ClientPlatform.APPLE_TV.name())
                .body(new PlaybackHeartbeatRequest(savedMovie.getId(), 1500.0, DURATION_SECONDS))
                .retrieve()
                .body(PlaybackProgressDto.class);
        assertThat(appleTvPause).isNotNull();
        assertThat(appleTvPause.completed()).isFalse();
        assertThat(appleTvPause.lastClientPlatform()).isEqualTo(ClientPlatform.APPLE_TV);

        // Step 3: Resume on ANDROID_TV & ANDROID -> assert DIRECT_PLAY HTTP 206 from 25:00 & pause at 50:00 (3000s)
        for (final ClientPlatform androidPlatform : List.of(ClientPlatform.ANDROID_TV, ClientPlatform.ANDROID)) {
            final MediaItemDto androidDetail = client.get()
                    .uri("/api/v1/media/{id}", savedMovie.getId())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                    .header(HEADER_PLATFORM, androidPlatform.name())
                    .retrieve()
                    .body(MediaItemDto.class);
            assertThat(androidDetail).isNotNull();
            assertThat(androidDetail.streamingMode().name()).isEqualTo("DIRECT_PLAY");
            assertThat(androidDetail.resumePositionSeconds()).isEqualTo(1500.0);
        }

        final StreamTokenResponse androidStreamToken = client.post()
                .uri("/api/v1/auth/stream-token")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                .header(HEADER_PLATFORM, ClientPlatform.ANDROID_TV.name())
                .body(new StreamTokenRequest(savedMovie.getId()))
                .retrieve()
                .body(StreamTokenResponse.class);
        assertThat(androidStreamToken).isNotNull();

        final ResponseEntity<byte[]> partialChunk = client.get()
                .uri("/api/v1/media/{id}/stream?streamToken={tok}",
                        savedMovie.getId(), androidStreamToken.streamToken())
                .header(HttpHeaders.RANGE, "bytes=0-65535")
                .retrieve()
                .toEntity(byte[].class);
        assertThat(partialChunk.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThat(partialChunk.getBody()).hasSize(65536);

        final PlaybackProgressDto androidTvPause = client.post()
                .uri("/api/v1/playback/progress")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                .header(HEADER_PLATFORM, ClientPlatform.ANDROID_TV.name())
                .body(new PlaybackHeartbeatRequest(savedMovie.getId(), 3000.0, DURATION_SECONDS))
                .retrieve()
                .body(PlaybackProgressDto.class);
        assertThat(androidTvPause).isNotNull();
        assertThat(androidTvPause.completed()).isFalse();
        assertThat(androidTvPause.lastClientPlatform()).isEqualTo(ClientPlatform.ANDROID_TV);

        // Step 4: Resume on WEB (sees 3000s), finish at 95% (5700s), verify item leaves Continue Watching on ALL 5 platforms
        final MediaItemDto webBeforeFinish = client.get()
                .uri("/api/v1/media/{id}", savedMovie.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                .header(HEADER_PLATFORM, ClientPlatform.WEB.name())
                .retrieve()
                .body(MediaItemDto.class);
        assertThat(webBeforeFinish).isNotNull();
        assertThat(webBeforeFinish.resumePositionSeconds()).isEqualTo(3000.0);

        final PlaybackProgressDto webComplete = client.post()
                .uri("/api/v1/playback/progress")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                .header(HEADER_PLATFORM, ClientPlatform.WEB.name())
                .body(new PlaybackHeartbeatRequest(savedMovie.getId(), 5700.0, DURATION_SECONDS))
                .retrieve()
                .body(PlaybackProgressDto.class);
        assertThat(webComplete).isNotNull();
        assertThat(webComplete.completed()).isTrue();

        for (final ClientPlatform platform : ClientPlatform.values()) {
            final CatalogSectionsResponse sections = client.get()
                    .uri("/api/v1/library/sections")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + iosLogin.accessToken())
                    .header(HEADER_PLATFORM, platform.name())
                    .retrieve()
                    .body(CatalogSectionsResponse.class);
            assertThat(sections).isNotNull();
            assertThat(sections.continueWatching())
                    .as("Completed item should leave Continue Watching on %s", platform)
                    .noneMatch(i -> i.id().equals(savedMovie.getId()));
        }
    }
}
