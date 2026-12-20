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
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.service.StructuredSubprocessRunner;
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
class StoryboardIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempPaths(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("storyboard-test.db");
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
    void shouldServeSidecarPosterSvgFallbackBackdropStoryboardVttAndCachedSpriteJpeg_whenAuthenticatedWithStreamToken()
            throws Exception {
        // Given: Movie directory with a sidecar poster.jpg but no backdrop (falls back to SVG)
        final Path movieDir = Files.createDirectories(tempDir.resolve("BladeRunner"));
        final Path mediaFile = Files.write(movieDir.resolve("BladeRunner.mkv"), new byte[512]);
        final byte[] sidecarJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, 0x01, 0x02, (byte) 0xFF, (byte) 0xD9};
        Files.write(movieDir.resolve("poster.jpg"), sidecarJpeg);

        final MediaItem movie = new MediaItem();
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Blade Runner <2049> & Beyond");
        movie.setFilePath(mediaFile.toAbsolutePath().toString());
        movie.setFileSizeBytes(512L);
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.HDR10);
        movie.setAudioCodec("eac3");
        movie.setAudioChannels(6);
        movie.setWidth(3840);
        movie.setHeight(2160);
        movie.setResolutionBadge("4K Ultra HD");
        movie.setDurationSeconds(65.0);
        movie.setBitrateBps(20_000_000L);
        movie.setReleaseYear(2017);
        final MediaItem saved = mediaItemRepository.saveAndFlush(movie);

        final byte[] generatedSpriteJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, 0x10, 0x20, 0x30, (byte) 0xFF, (byte) 0xD9};
        when(subprocessRunner.run(anyList(), any(Duration.class))).thenAnswer(invocation -> {
            final List<String> cmd = invocation.getArgument(0);
            final String outPath = cmd.getLast();
            if (outPath.endsWith("-storyboard.jpg")) {
                Files.write(Path.of(outPath), generatedSpriteJpeg);
                return new SubprocessResult(0, "", "");
            }
            // Simulate frame extraction unavailable for backdrop -> triggers SVG fallback
            return new SubprocessResult(1, "", "ffmpeg unavailable");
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
        final String streamToken = tokenRes.streamToken();

        // When 1: Sidecar poster served directly
        final ResponseEntity<byte[]> posterRes = client.get()
                .uri("/api/v1/media/{id}/artwork/poster?streamToken={tok}", saved.getId(), streamToken)
                .retrieve()
                .toEntity(byte[].class);

        // When 2: Missing backdrop falls back to escaped dark-cinema SVG
        final ResponseEntity<String> backdropRes = client.get()
                .uri("/api/v1/media/{id}/artwork/backdrop?streamToken={tok}", saved.getId(), streamToken)
                .retrieve()
                .toEntity(String.class);

        // When 3: Storyboard VTT cues
        final ResponseEntity<String> vttRes = client.get()
                .uri("/api/v1/media/{id}/storyboard.vtt?streamToken={tok}", saved.getId(), streamToken)
                .retrieve()
                .toEntity(String.class);

        // When 4: Storyboard sprite sheet generated once, then served from disk cache
        final ResponseEntity<byte[]> spriteFirst = client.get()
                .uri("/api/v1/media/{id}/storyboard.jpg?streamToken={tok}", saved.getId(), streamToken)
                .retrieve()
                .toEntity(byte[].class);
        final ResponseEntity<byte[]> spriteCached = client.get()
                .uri("/api/v1/media/{id}/storyboard.jpg?streamToken={tok}", saved.getId(), streamToken)
                .retrieve()
                .toEntity(byte[].class);

        // Then
        assertThat(posterRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(posterRes.getHeaders().getContentType().toString()).contains("image/jpeg");
        assertThat(posterRes.getBody()).isEqualTo(sidecarJpeg);

        assertThat(backdropRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(backdropRes.getHeaders().getContentType().toString()).contains("image/svg+xml");
        assertThat(backdropRes.getBody())
                .contains("Blade Runner &lt;2049&gt; &amp; Beyond")
                .contains("2017 • 4K Ultra HD");

        assertThat(vttRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(vttRes.getHeaders().getContentType().toString()).contains("text/vtt");
        assertThat(vttRes.getBody())
                .contains("00:00:00.000 --> 00:00:10.000\nstoryboard.jpg?streamToken=" + streamToken + "#xywh=0,0,160,90")
                .contains("00:01:00.000 --> 00:01:05.000\nstoryboard.jpg?streamToken=" + streamToken + "#xywh=160,90,160,90");

        assertThat(spriteFirst.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(spriteFirst.getHeaders().getContentType().toString()).contains("image/jpeg");
        assertThat(spriteFirst.getBody()).isEqualTo(generatedSpriteJpeg);
        assertThat(spriteCached.getBody()).isEqualTo(generatedSpriteJpeg);

        // 1 failed backdrop frame extraction + 1 sprite generation (cached on 2nd sprite request) = 2 total calls
        verify(subprocessRunner, times(2)).run(anyList(), any(Duration.class));
    }
}
