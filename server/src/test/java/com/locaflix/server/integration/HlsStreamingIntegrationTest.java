package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.service.StreamingDecisionService;
import com.locaflix.server.service.TranscodingService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class HlsStreamingIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("hls-streaming-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @MockitoBean
    private TranscodingService transcodingService;

    @Test
    void shouldServeMasterPlaylistVariantPlaylistInitAndSegmentsAuthenticatedByStreamToken_whenClientStreamsHls()
            throws Exception {
        // Given
        final Path fakeMkv = Files.write(tempDir.resolve("interstellar.mkv"), new byte[1024]);
        final Path initFile = Files.write(tempDir.resolve("init.mp4"), "fmp4-init-bytes".getBytes(StandardCharsets.UTF_8));
        final Path m4sFile = Files.write(tempDir.resolve("segment_00000.m4s"), "fmp4-seg0-bytes".getBytes(StandardCharsets.UTF_8));
        final Path tsFile = Files.write(tempDir.resolve("segment_00000.ts"), "mpegts-seg0-bytes".getBytes(StandardCharsets.UTF_8));

        final MediaItem movie = new MediaItem();
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Interstellar");
        movie.setFilePath(fakeMkv.toAbsolutePath().toString());
        movie.setFileSizeBytes(1024L);
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.HDR10);
        movie.setAudioCodec("truehd");
        movie.setAudioChannels(8);
        movie.setWidth(3840);
        movie.setHeight(2160);
        movie.setResolutionBadge("4K Ultra HD");
        movie.setDurationSeconds(10.0);
        movie.setBitrateBps(24_000_000L);
        final MediaItem saved = mediaItemRepository.saveAndFlush(movie);

        when(transcodingService.ensureInitSegmentReady(
                any(MediaItem.class), eq(TranscodeMode.REMUX), eq(TranscodeQuality.ORIGINAL),
                eq(StreamingDecisionService.SEGMENT_TYPE_FMP4), eq("aac")))
                .thenReturn(initFile);
        when(transcodingService.ensureSegmentReady(
                any(MediaItem.class), eq(TranscodeMode.REMUX), eq(TranscodeQuality.ORIGINAL),
                eq(StreamingDecisionService.SEGMENT_TYPE_FMP4), eq("aac"), eq(0)))
                .thenReturn(m4sFile);
        when(transcodingService.ensureSegmentReady(
                any(MediaItem.class), eq(TranscodeMode.TRANSCODE), eq(TranscodeQuality.P720),
                eq(StreamingDecisionService.SEGMENT_TYPE_MPEGTS), eq("aac"), eq(0)))
                .thenReturn(tsFile);

        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        // 1. Unauthenticated HLS request -> 401
        final ResponseEntity<String> unauthResponse = client.get()
                .uri("/api/v1/media/{id}/hls/master.m3u8?mode=remux", saved.getId())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));
        assertThat(unauthResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // 2. Login + issue media-scoped streamToken
        final AuthTokenResponse auth = client.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest("admin", "test-admin-password"))
                .retrieve()
                .body(AuthTokenResponse.class);
        final StreamTokenResponse tokenRes = client.post()
                .uri("/api/v1/auth/stream-token")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.accessToken())
                .body(new StreamTokenRequest(saved.getId()))
                .retrieve()
                .body(StreamTokenResponse.class);
        final String streamToken = tokenRes.streamToken();

        // When 3: Fetch master.m3u8, original/index.m3u8, init.mp4, segment_00000.m4s, and 720p/segment_00000.ts using ONLY ?streamToken=
        final ResponseEntity<String> masterRes = client.get()
                .uri("/api/v1/media/{id}/hls/master.m3u8?mode=remux&streamToken={tok}", saved.getId(), streamToken)
                .header("X-Locaflix-Client-Platform", "APPLE_TV")
                .retrieve()
                .toEntity(String.class);

        final ResponseEntity<String> variantRes = client.get()
                .uri("/api/v1/media/{id}/hls/original/index.m3u8?mode=remux&segmentType=fmp4&streamToken={tok}", saved.getId(), streamToken)
                .header("X-Locaflix-Client-Platform", "APPLE_TV")
                .retrieve()
                .toEntity(String.class);

        final ResponseEntity<byte[]> initRes = client.get()
                .uri("/api/v1/media/{id}/hls/original/init.mp4?mode=remux&segmentType=fmp4&streamToken={tok}", saved.getId(), streamToken)
                .header("X-Locaflix-Client-Platform", "APPLE_TV")
                .retrieve()
                .toEntity(byte[].class);

        final ResponseEntity<byte[]> m4sRes = client.get()
                .uri("/api/v1/media/{id}/hls/original/segment_00000.m4s?mode=remux&segmentType=fmp4&streamToken={tok}", saved.getId(), streamToken)
                .header("X-Locaflix-Client-Platform", "APPLE_TV")
                .retrieve()
                .toEntity(byte[].class);

        final ResponseEntity<byte[]> tsRes = client.get()
                .uri("/api/v1/media/{id}/hls/720p/segment_00000.ts?mode=transcode&streamToken={tok}", saved.getId(), streamToken)
                .header("X-Locaflix-Client-Platform", "WEB")
                .retrieve()
                .toEntity(byte[].class);

        // Then
        assertThat(masterRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(masterRes.getHeaders().getContentType().toString()).contains("application/vnd.apple.mpegurl");
        assertThat(masterRes.getBody()).contains("original/index.m3u8?mode=remux&segmentType=fmp4&streamToken=" + streamToken);

        assertThat(variantRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(variantRes.getBody())
                .contains("#EXT-X-MAP:URI=\"init.mp4?mode=remux&segmentType=fmp4&streamToken=" + streamToken + "\"")
                .contains("segment_00000.m4s?mode=remux&segmentType=fmp4&streamToken=" + streamToken)
                .contains("segment_00003.m4s");

        assertThat(initRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(initRes.getHeaders().getContentType().toString()).contains("video/mp4");
        assertThat(initRes.getBody()).isEqualTo("fmp4-init-bytes".getBytes(StandardCharsets.UTF_8));

        assertThat(m4sRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(m4sRes.getHeaders().getContentType().toString()).contains("video/iso.segment");
        assertThat(m4sRes.getBody()).isEqualTo("fmp4-seg0-bytes".getBytes(StandardCharsets.UTF_8));

        assertThat(tsRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tsRes.getHeaders().getContentType().toString()).contains("video/mp2t");
        assertThat(tsRes.getBody()).isEqualTo("mpegts-seg0-bytes".getBytes(StandardCharsets.UTF_8));
    }
}
