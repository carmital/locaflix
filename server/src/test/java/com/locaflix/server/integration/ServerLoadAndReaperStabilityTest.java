package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import com.locaflix.server.security.StreamTokenService;
import com.locaflix.server.service.FFmpegCommandBuilder;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StreamingDecisionService;
import com.locaflix.server.service.TranscodeProcessLauncher;
import com.locaflix.server.service.TranscodingService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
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
class ServerLoadAndReaperStabilityTest {

    private static final int CONCURRENT_DIRECT_PLAY_STREAMS = 16;
    private static final int CONCURRENT_HEARTBEAT_WRITERS = 24;
    private static final int CONCURRENT_CATALOG_READERS = 12;

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("load-reaper-stress.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
        registry.add("locaflix.media.scratch-dir", () -> tempDir.resolve("scratch").toAbsolutePath().toString());
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private StreamTokenService streamTokenService;

    @Autowired
    private FFmpegCommandBuilder commandBuilder;

    @Autowired
    private HardwareEncoderDetector hardwareEncoderDetector;

    @Test
    void shouldHandleConcurrentVirtualThreadStreamsHeartbeatsAndCatalogReadsWithZeroSqliteBusyErrors() throws Exception {
        // Given: 2 MB media file & authenticated admin user
        final byte[] payload = new byte[2 * 1024 * 1024];
        new Random(2026L).nextBytes(payload);
        final Path mediaFile = Files.write(tempDir.resolve("stress-4k-directplay.mp4"), payload);

        final MediaItem item = new MediaItem();
        item.setMediaType(MediaType.MOVIE);
        item.setTitle("Virtual Thread Load Test Movie");
        item.setFilePath(mediaFile.toAbsolutePath().normalize().toString());
        item.setFileSizeBytes(payload.length);
        item.setContainerFormat("mp4");
        item.setVideoCodec("h264");
        item.setAudioCodec("aac");
        item.setDurationSeconds(7200.0);
        final MediaItem saved = mediaItemRepository.saveAndFlush(item);

        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final String bearer = "Bearer " + jwtTokenProvider.generateAccessToken(admin);
        final StreamTokenResponse streamToken = streamTokenService.issueStreamToken(admin.getId(), saved.getId());

        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        final List<Throwable> errors = new CopyOnWriteArrayList<>();
        final AtomicInteger streamSuccessCount = new AtomicInteger();
        final AtomicInteger heartbeatSuccessCount = new AtomicInteger();
        final AtomicInteger catalogSuccessCount = new AtomicInteger();

        // When: Fan out simultaneous Direct Play byte-range streams + SQLite WAL heartbeat writes + catalog reads on Virtual Threads
        try (ExecutorService vthreads = Executors.newVirtualThreadPerTaskExecutor()) {
            final List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < CONCURRENT_DIRECT_PLAY_STREAMS; i++) {
                final long start = (long) i * 65_536L;
                final long end = start + 65_535L;
                futures.add(vthreads.submit(() -> {
                    try {
                        final ResponseEntity<byte[]> resp = client.get()
                                .uri("/api/v1/media/{id}/stream?streamToken={tok}",
                                        saved.getId(), streamToken.streamToken())
                                .header(HttpHeaders.RANGE, "bytes=" + start + "-" + end)
                                .retrieve()
                                .toEntity(byte[].class);
                        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
                        assertThat(resp.getBody()).hasSize(65_536);
                        streamSuccessCount.incrementAndGet();
                    } catch (final Throwable t) {
                        errors.add(t);
                    }
                }));
            }

            for (int i = 0; i < CONCURRENT_HEARTBEAT_WRITERS; i++) {
                final double position = 100.0 + (i * 45.0);
                final ClientPlatform platform = ClientPlatform.values()[i % ClientPlatform.values().length];
                futures.add(vthreads.submit(() -> {
                    try {
                        final PlaybackProgressDto progress = client.post()
                                .uri("/api/v1/playback/progress")
                                .header(HttpHeaders.AUTHORIZATION, bearer)
                                .header("X-Locaflix-Client-Platform", platform.name())
                                .body(new PlaybackHeartbeatRequest(saved.getId(), position, 7200.0))
                                .retrieve()
                                .body(PlaybackProgressDto.class);
                        assertThat(progress).isNotNull();
                        assertThat(progress.mediaId()).isEqualTo(saved.getId());
                        heartbeatSuccessCount.incrementAndGet();
                    } catch (final Throwable t) {
                        errors.add(t);
                    }
                }));
            }

            for (int i = 0; i < CONCURRENT_CATALOG_READERS; i++) {
                futures.add(vthreads.submit(() -> {
                    try {
                        final ResponseEntity<String> resp = client.get()
                                .uri("/api/v1/library/sections")
                                .header(HttpHeaders.AUTHORIZATION, bearer)
                                .retrieve()
                                .toEntity(String.class);
                        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
                        catalogSuccessCount.incrementAndGet();
                    } catch (final Throwable t) {
                        errors.add(t);
                    }
                }));
            }

            for (final Future<?> future : futures) {
                future.get();
            }
        }

        // Then: Zero SQLITE_BUSY or concurrency failures across all 52 concurrent virtual-thread requests
        assertThat(errors).isEmpty();
        assertThat(streamSuccessCount.get()).isEqualTo(CONCURRENT_DIRECT_PLAY_STREAMS);
        assertThat(heartbeatSuccessCount.get()).isEqualTo(CONCURRENT_HEARTBEAT_WRITERS);
        assertThat(catalogSuccessCount.get()).isEqualTo(CONCURRENT_CATALOG_READERS);
    }

    @Test
    void shouldSurviveRapidHlsSeekRestartsAndReapIdleSessionsWithZeroLeakedProcessesOrScratchDirs() throws Exception {
        // Given: Mutable clock + lightweight OS processes tracked for leak verification
        final AtomicReference<Instant> nowRef = new AtomicReference<>(Instant.parse("2026-12-21T12:00:00Z"));
        final Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(final java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return nowRef.get();
            }
        };

        final Path mediaFile = Files.write(tempDir.resolve("rapid-seek-source.mkv"), new byte[512]);
        final MediaItem item = new MediaItem();
        item.setId(777L);
        item.setTitle("Rapid Seek Stress Film");
        item.setFilePath(mediaFile.toString());
        item.setDurationSeconds(3600.0);

        final List<Process> spawnedProcesses = new CopyOnWriteArrayList<>();
        final boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        final TranscodeProcessLauncher trackingLauncher = (ffmpegCommand, workingDir) -> {
            final int startNumber = extractStartNumber(ffmpegCommand);
            final Path segFile = workingDir.resolve(String.format("segment_%05d.ts", startNumber));
            final List<String> osCmd = isWindows
                    ? List.of("powershell", "-NoProfile", "-Command",
                    "[IO.File]::WriteAllText('" + segFile.toString().replace("'", "''") + "', 'seg-" + startNumber + "'); Start-Sleep -Seconds 30")
                    : List.of("sh", "-c",
                    "printf 'seg-" + startNumber + "' > '" + segFile + "' && sleep 30");
            final Process proc = new ProcessBuilder(osCmd).directory(workingDir.toFile()).start();
            spawnedProcesses.add(proc);
            return proc;
        };

        final Path stressScratch = tempDir.resolve("reaper-stress-scratch");
        final TranscodingService transcodingService = new TranscodingService(
                new LocaflixMediaProperties(List.of(), stressScratch.toString(), 4_194_304L, false, 50, "", "https://api.themoviedb.org/3"),
                new LocaflixTranscodeProperties(3.0, 30L, 10_000L, 15_000L, 4, "ffmpeg"),
                commandBuilder,
                hardwareEncoderDetector,
                mutableClock,
                trackingLauncher);

        try {
            // When 1: Perform 4 rapid timeline seeks across the movie (0 -> 20 -> 50 -> 10)
            final int[] seekTargets = {0, 20, 50, 10};
            for (final int target : seekTargets) {
                final Path seg = transcodingService.ensureSegmentReady(
                        item, TranscodeMode.TRANSCODE, TranscodeQuality.P720,
                        StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", target);
                assertThat(Files.readString(seg)).isEqualTo("seg-" + target);
            }

            final var key = new TranscodingService.TranscodeSessionKey(
                    777L, TranscodeMode.TRANSCODE, TranscodeQuality.P720, StreamingDecisionService.SEGMENT_TYPE_MPEGTS);
            final Path sessionDir = transcodingService.getSessionDirectory(key);
            assertThat(transcodingService.getSessionRestartCount(key)).isEqualTo(3);
            assertThat(transcodingService.activeSessionCount()).isEqualTo(1);
            assertThat(sessionDir).exists();

            // When 2: Advance clock past idleTimeoutSeconds (30s) and trigger reaper
            nowRef.set(nowRef.get().plus(Duration.ofSeconds(45)));
            transcodingService.reapIdleSessions();

            // Wait briefly for OS process termination signals to settle
            for (final Process proc : spawnedProcesses) {
                proc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
            }

            // Then: Zero active sessions, zero leaked OS processes, deterministic scratch directory cleanup
            assertThat(transcodingService.activeSessionCount()).isZero();
            assertThat(sessionDir).doesNotExist();
            assertThat(spawnedProcesses).hasSize(4);
            assertThat(spawnedProcesses).noneMatch(Process::isAlive);
        } finally {
            transcodingService.shutdownAllSessions();
            for (final Process proc : spawnedProcesses) {
                if (proc.isAlive()) {
                    proc.destroyForcibly();
                }
            }
        }
    }

    private static int extractStartNumber(final List<String> ffmpegCommand) throws IOException {
        for (int i = 0; i < ffmpegCommand.size() - 1; i++) {
            if ("-start_number".equals(ffmpegCommand.get(i))) {
                return Integer.parseInt(ffmpegCommand.get(i + 1));
            }
        }
        throw new IOException("Missing -start_number in command: " + ffmpegCommand);
    }
}
