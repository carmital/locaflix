package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.service.FFmpegCommandBuilder;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StreamingDecisionService;
import com.locaflix.server.service.StructuredSubprocessRunner;
import com.locaflix.server.service.TranscodeProcessLauncher;
import com.locaflix.server.service.TranscodingService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TranscodingSupervisorIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempPaths(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("transcode-supervisor-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
        registry.add("locaflix.media.scratch-dir", () -> tempDir.resolve("scratch").toAbsolutePath().toString());
    }

    @Autowired
    private FFmpegCommandBuilder commandBuilder;

    @Autowired
    private HardwareEncoderDetector hardwareEncoderDetector;

    @Autowired
    private StructuredSubprocessRunner subprocessRunner;

    @Autowired
    private TranscodingService springTranscodingService;

    @Test
    void shouldSuperviseRealSubprocessSeekRestartAndCleanScratchDirectory_whenUsingStructuredTaskScope() throws Exception {
        // Given: a real OS subprocess launcher that writes segment files and stays alive briefly to test cancellation
        final Path mediaFile = Files.write(tempDir.resolve("sample-source.mkv"), new byte[512]);
        final MediaItem item = new MediaItem();
        item.setId(901L);
        item.setTitle("Integration Test Film");
        item.setFilePath(mediaFile.toString());
        item.setDurationSeconds(120.0);

        final boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        final TranscodeProcessLauncher realOsSegmentWriter = (ffmpegCommand, workingDir) -> {
            final int startNumber = extractStartNumber(ffmpegCommand);
            final String segName = String.format("segment_%05d.ts", startNumber);
            final Path target = workingDir.resolve(segName);
            final List<String> osCommand = isWindows
                    ? List.of("powershell", "-NoProfile", "-Command",
                    "[IO.File]::WriteAllText('" + target.toString().replace("'", "''") + "', 'ts-payload-" + startNumber + "'); Start-Sleep -Seconds 10")
                    : List.of("sh", "-c",
                    "printf 'ts-payload-" + startNumber + "' > '" + target + "' && sleep 10");
            return new ProcessBuilder(osCommand).directory(workingDir.toFile()).start();
        };

        final Path localScratch = tempDir.resolve("local-supervisor-scratch");
        final TranscodingService service = new TranscodingService(
                new LocaflixMediaProperties(List.of(), localScratch.toString(), 4_194_304L, false, 50, "", "https://api.themoviedb.org/3"),
                new LocaflixTranscodeProperties(3.0, 60L, 5_000L, 15_000L, 4, "ffmpeg"),
                commandBuilder,
                hardwareEncoderDetector,
                Clock.systemUTC(),
                realOsSegmentWriter);

        try {
            // When 1: initial segment 0
            final Path seg0 = service.ensureSegmentReady(
                    item, TranscodeMode.TRANSCODE, TranscodeQuality.P480,
                    StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 0);
            final String seg0Content = Files.readString(seg0);

            // When 2: seek to segment 12 -> restarts subprocess and cleans stale segments
            final Path seg12 = service.ensureSegmentReady(
                    item, TranscodeMode.TRANSCODE, TranscodeQuality.P480,
                    StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 12);
            final String seg12Content = Files.readString(seg12);

            final var key = new TranscodingService.TranscodeSessionKey(
                    901L, TranscodeMode.TRANSCODE, TranscodeQuality.P480, StreamingDecisionService.SEGMENT_TYPE_MPEGTS);
            final Path sessionDir = service.getSessionDirectory(key);

            // Then
            assertThat(seg0Content).isEqualTo("ts-payload-0");
            assertThat(seg12Content).isEqualTo("ts-payload-12");
            assertThat(service.getSessionRestartCount(key)).isEqualTo(1);
            assertThat(sessionDir).exists();

            // When 3: shutdown destroys subprocess and deletes scratch dir
            service.shutdownAllSessions();

            assertThat(service.activeSessionCount()).isZero();
            assertThat(sessionDir).doesNotExist();
        } finally {
            service.shutdownAllSessions();
        }
    }

    @Test
    void shouldExecuteRealFfmpegRemuxAndTranscode_whenFfmpegInstalledOnHost() throws Exception {
        if (!isFfmpegAvailable()) {
            return;
        }

        // Given: generate a real 6-second H.264/AAC MKV fixture with FFmpeg
        final Path sampleMkv = tempDir.resolve("real-fixture.mkv");
        final SubprocessResult genResult = subprocessRunner.run(List.of(
                "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
                "-f", "lavfi", "-i", "testsrc=duration=6:size=320x240:rate=24",
                "-f", "lavfi", "-i", "sine=frequency=440:duration=6",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-g", "24",
                "-c:a", "aac",
                sampleMkv.toString()), Duration.ofSeconds(30));
        assertThat(genResult.isSuccess()).as("FFmpeg fixture generation stderr: %s", genResult.stderr()).isTrue();

        final MediaItem item = new MediaItem();
        item.setId(902L);
        item.setTitle("Real FFmpeg Fixture");
        item.setFilePath(sampleMkv.toString());
        item.setContainerFormat("mkv");
        item.setVideoCodec("h264");
        item.setAudioCodec("aac");
        item.setDurationSeconds(6.0);

        try {
            // When: Tier 2 fMP4 remux (-c:v copy)
            final Path initMp4 = springTranscodingService.ensureInitSegmentReady(
                    item, TranscodeMode.REMUX, TranscodeQuality.ORIGINAL,
                    StreamingDecisionService.SEGMENT_TYPE_FMP4, "copy");
            final Path firstM4s = springTranscodingService.ensureSegmentReady(
                    item, TranscodeMode.REMUX, TranscodeQuality.ORIGINAL,
                    StreamingDecisionService.SEGMENT_TYPE_FMP4, "copy", 0);

            // When 2: Tier 3 adaptive HLS transcode (480p MPEG-TS)
            final Path firstTs = springTranscodingService.ensureSegmentReady(
                    item, TranscodeMode.TRANSCODE, TranscodeQuality.P480,
                    StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 0);

            // Then
            assertThat(initMp4).exists().isNotEmptyFile();
            assertThat(firstM4s).exists().isNotEmptyFile();
            assertThat(firstTs).exists().isNotEmptyFile();
            assertThat(Files.size(initMp4)).isGreaterThan(100L);
            assertThat(Files.size(firstM4s)).isGreaterThan(100L);
            assertThat(Files.size(firstTs)).isGreaterThan(100L);
        } finally {
            springTranscodingService.shutdownAllSessions();
        }
    }

    private boolean isFfmpegAvailable() {
        try {
            final SubprocessResult result = subprocessRunner.run(List.of("ffmpeg", "-version"), Duration.ofSeconds(5));
            return result.isSuccess();
        } catch (final RuntimeException _) {
            return false;
        }
    }

    private static int extractStartNumber(final List<String> command) throws IOException {
        final int idx = command.indexOf("-start_number");
        if (idx >= 0 && idx + 1 < command.size()) {
            return Integer.parseInt(command.get(idx + 1));
        }
        return 0;
    }
}
