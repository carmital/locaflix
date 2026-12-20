package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Random;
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
class DirectPlayStreamingIntegrationTest {

    private static final int TEN_MB = 10 * 1024 * 1024;
    private static final int FOUR_MB = 4 * 1024 * 1024;

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("direct-play-test.db");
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
    void shouldStream10MbFileAcross4MbHttp206ChunksWithExactSha256Integrity_whenDirectPlaying() throws Exception {
        // Given
        final byte[] originalBytes = new byte[TEN_MB];
        new Random(42L).nextBytes(originalBytes);
        final Path mediaFile = Files.write(tempDir.resolve("sample-4k-test.mp4"), originalBytes);
        final String expectedSha256 = sha256Hex(originalBytes);

        final MediaItem item = new MediaItem();
        item.setMediaType(MediaType.MOVIE);
        item.setTitle("Sample Direct Play Movie");
        item.setFilePath(mediaFile.toAbsolutePath().normalize().toString());
        item.setFileSizeBytes(TEN_MB);
        item.setContainerFormat("mp4");
        item.setVideoCodec("h264");
        item.setAudioCodec("aac");
        item.setDurationSeconds(600.0);
        item.setBitrateBps(12_000_000L);
        final MediaItem saved = mediaItemRepository.saveAndFlush(item);

        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final String bearerToken = "Bearer " + jwtTokenProvider.generateAccessToken(admin);

        final RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader(HttpHeaders.AUTHORIZATION, bearerToken)
                .build();

        // When: fetch sequentially across 4 MB chunks (4MB + 4MB + 2MB = 10MB)
        final ByteArrayOutputStream reassembled = new ByteArrayOutputStream(TEN_MB);
        long offset = 0;
        int chunkCount = 0;

        while (offset < TEN_MB) {
            final long currentOffset = offset;
            final ResponseEntity<byte[]> response = client.get()
                    .uri("/api/v1/media/{id}/stream", saved.getId())
                    .header(HttpHeaders.RANGE, "bytes=" + currentOffset + "-")
                    .retrieve()
                    .toEntity(byte[].class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
            assertThat(response.getHeaders().getFirst(HttpHeaders.ACCEPT_RANGES)).isEqualTo("bytes");
            assertThat(response.getHeaders().getContentType()).isNotNull();
            assertThat(response.getHeaders().getContentType().toString()).contains("video/mp4");

            final byte[] chunk = response.getBody();
            assertThat(chunk).isNotNull();
            assertThat(chunk.length).isLessThanOrEqualTo(FOUR_MB);
            reassembled.write(chunk);
            offset += chunk.length;
            chunkCount++;
        }

        // Also verify 416 on out-of-bounds range
        final ResponseEntity<String> invalidRangeResponse = client.get()
                .uri("/api/v1/media/{id}/stream", saved.getId())
                .header(HttpHeaders.RANGE, "bytes=" + (TEN_MB + 100) + "-")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(res.bodyTo(String.class)));

        // Then
        assertThat(chunkCount).isEqualTo(3);
        assertThat(reassembled.size()).isEqualTo(TEN_MB);
        assertThat(sha256Hex(reassembled.toByteArray())).isEqualTo(expectedSha256);
        assertThat(invalidRangeResponse.getStatusCode()).isEqualTo(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
        assertThat(invalidRangeResponse.getHeaders().getFirst(HttpHeaders.CONTENT_RANGE)).isEqualTo("bytes */" + TEN_MB);
    }

    private static String sha256Hex(final byte[] data) throws Exception {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(data));
    }
}
