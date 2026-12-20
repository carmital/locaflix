package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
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
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class StreamTokenAuthIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("stream-token-auth.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldAuthorizeDirectPlayWithScopedStreamTokenAndRejectCrossMediaOrApiReuse_whenStreaming() throws Exception {
        // Given
        final byte[] bytesA = "LOCAFLIX-MEDIA-A-STREAM-BYTES-0123456789".getBytes(StandardCharsets.UTF_8);
        final byte[] bytesB = "LOCAFLIX-MEDIA-B-STREAM-BYTES-9876543210".getBytes(StandardCharsets.UTF_8);
        final Path fileA = Files.write(tempDir.resolve("media-a.mp4"), bytesA);
        final Path fileB = Files.write(tempDir.resolve("media-b.mp4"), bytesB);

        final MediaItem mediaA = mediaItemRepository.saveAndFlush(createMovie("Movie A", fileA, bytesA.length));
        final MediaItem mediaB = mediaItemRepository.saveAndFlush(createMovie("Movie B", fileB, bytesB.length));

        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final String bearerJwt = "Bearer " + jwtTokenProvider.generateAccessToken(admin);

        final RestClient anonymousClient = RestClient.builder().baseUrl("http://localhost:" + port).build();
        final RestClient authenticatedClient = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader(HttpHeaders.AUTHORIZATION, bearerJwt)
                .build();

        // 1. No credentials -> 401
        final ResponseEntity<String> unauthenticatedStream = anonymousClient.get()
                .uri("/api/v1/media/{id}/stream", mediaA.getId())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // 2. Mint scoped streamToken for mediaA
        final StreamTokenResponse tokenResponse = authenticatedClient.post()
                .uri("/api/v1/auth/stream-token")
                .body(new StreamTokenRequest(mediaA.getId()))
                .retrieve()
                .body(StreamTokenResponse.class);
        assertThat(tokenResponse).isNotNull();

        // 3. Stream mediaA using ONLY ?streamToken= (zero Authorization header!) -> 206 Partial Content
        final ResponseEntity<byte[]> streamWithToken = anonymousClient.get()
                .uri("/api/v1/media/{id}/stream?streamToken={token}", mediaA.getId(), tokenResponse.streamToken())
                .header(HttpHeaders.RANGE, "bytes=0-15")
                .retrieve()
                .toEntity(byte[].class);

        // 4. Cross-mediaId replay on mediaB -> 401
        final ResponseEntity<String> crossMediaAttempt = anonymousClient.get()
                .uri("/api/v1/media/{id}/stream?streamToken={token}", mediaB.getId(), tokenResponse.streamToken())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // 5. Attempting to use streamToken on regular REST API (/auth/me) -> 401
        final ResponseEntity<String> apiReuseAttempt = anonymousClient.get()
                .uri("/api/v1/auth/me?streamToken={token}", tokenResponse.streamToken())
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(res.bodyTo(String.class)));

        // Then
        assertThat(unauthenticatedStream.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(streamWithToken.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThat(new String(streamWithToken.getBody(), StandardCharsets.UTF_8)).isEqualTo("LOCAFLIX-MEDIA-A");
        assertThat(crossMediaAttempt.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(apiReuseAttempt.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static MediaItem createMovie(final String title, final Path file, final long size) {
        final MediaItem item = new MediaItem();
        item.setMediaType(MediaType.MOVIE);
        item.setTitle(title);
        item.setFilePath(file.toAbsolutePath().normalize().toString());
        item.setFileSizeBytes(size);
        item.setContainerFormat("mp4");
        item.setVideoCodec("h264");
        item.setAudioCodec("aac");
        item.setDurationSeconds(120.0);
        item.setBitrateBps(4_000_000L);
        return item;
    }
}
