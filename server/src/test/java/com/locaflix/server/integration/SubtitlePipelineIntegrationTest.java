package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.service.StructuredSubprocessRunner;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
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
class SubtitlePipelineIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempPaths(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("subtitle-pipeline-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
        registry.add("locaflix.media.scratch-dir", () -> tempDir.resolve("scratch").toAbsolutePath().toString());
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @MockitoBean
    private StructuredSubprocessRunner subprocessRunner;

    @Test
    void shouldConvertSidecarSrtAndExtractAndCacheEmbeddedSubtitle_whenRequestedWithStreamToken() throws Exception {
        // Given
        final Path mediaFile = Files.write(tempDir.resolve("arrival.mkv"), new byte[256]);
        final Path sidecarSrt = Files.writeString(
                tempDir.resolve("arrival.en.srt"),
                "\uFEFF1\r\n00:00:02,000 --> 00:00:05,250\r\nLanguage is the foundation.\r\n",
                StandardCharsets.UTF_8);

        final MediaItem movie = new MediaItem();
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Arrival");
        movie.setFilePath(mediaFile.toAbsolutePath().toString());
        movie.setFileSizeBytes(256L);
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.SDR);
        movie.setAudioCodec("aac");
        movie.setAudioChannels(6);
        movie.setWidth(1920);
        movie.setHeight(1080);
        movie.setResolutionBadge("1080p");
        movie.setDurationSeconds(6960.0);
        movie.setBitrateBps(8_000_000L);
        movie.addSubtitleTrack(new SubtitleTrack(0, "en", "English (SRT)", "subrip", false, sidecarSrt.toAbsolutePath().toString()));
        movie.addSubtitleTrack(new SubtitleTrack(3, "es", "Spanish (Embedded)", "subrip", true, null));
        final MediaItem saved = mediaItemRepository.saveAndFlush(movie);

        when(subprocessRunner.run(anyList(), any(Duration.class))).thenAnswer(invocation -> {
            final List<String> cmd = invocation.getArgument(0);
            final Path outPath = Path.of(cmd.getLast());
            Files.writeString(outPath, "WEBVTT\n\n00:00:03.000 --> 00:00:06.000\nHola mundo\n", StandardCharsets.UTF_8);
            return new SubprocessResult(0, "", "");
        });

        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();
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

        // When 1: Sidecar SRT converted to WebVTT
        final ResponseEntity<String> srtResponse = client.get()
                .uri("/api/v1/media/{id}/subtitles/0?streamToken={tok}", saved.getId(), tokenRes.streamToken())
                .retrieve()
                .toEntity(String.class);

        // When 2: Embedded subtitle extracted via FFmpeg once, then served from disk cache on 2nd request
        final ResponseEntity<String> embeddedFirst = client.get()
                .uri("/api/v1/media/{id}/subtitles/3?streamToken={tok}", saved.getId(), tokenRes.streamToken())
                .retrieve()
                .toEntity(String.class);
        final ResponseEntity<String> embeddedCached = client.get()
                .uri("/api/v1/media/{id}/subtitles/3?streamToken={tok}", saved.getId(), tokenRes.streamToken())
                .retrieve()
                .toEntity(String.class);

        // Then
        assertThat(srtResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(srtResponse.getHeaders().getContentType().toString()).contains("text/vtt");
        assertThat(srtResponse.getBody())
                .startsWith("WEBVTT\n\n")
                .contains("00:00:02.000 --> 00:00:05.250\nLanguage is the foundation.");

        assertThat(embeddedFirst.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(embeddedFirst.getBody()).contains("Hola mundo");
        assertThat(embeddedCached.getBody()).contains("Hola mundo");

        // Subprocess extraction ran only once because the second request hit the disk cache
        verify(subprocessRunner, times(1)).run(anyList(), any(Duration.class));
    }
}
