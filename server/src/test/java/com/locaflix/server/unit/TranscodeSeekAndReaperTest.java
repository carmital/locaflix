package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.service.FFmpegCommandBuilder;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StreamingDecisionService;
import com.locaflix.server.service.TranscodeProcessLauncher;
import com.locaflix.server.service.TranscodingService;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TranscodeSeekAndReaperTest {

    @TempDir
    Path tempDir;

    @Mock
    private HardwareEncoderDetector hardwareEncoderDetector;

    private AtomicReference<Instant> currentInstant;
    private List<List<String>> launchedCommands;
    private List<FakeFfmpegProcess> launchedProcesses;
    private TranscodingService transcodingService;
    private MediaItem sampleMedia;

    @BeforeEach
    void setUp() throws IOException {
        currentInstant = new AtomicReference<>(Instant.parse("2026-12-20T00:00:00Z"));
        final Clock mutableClock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(final ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentInstant.get();
            }
        };

        launchedCommands = new CopyOnWriteArrayList<>();
        launchedProcesses = new CopyOnWriteArrayList<>();

        final TranscodeProcessLauncher fakeLauncher = (command, workingDir) -> {
            launchedCommands.add(new ArrayList<>(command));
            final int startNumber = extractIntArg(command, "-start_number", 0);
            final boolean isFmp4 = command.contains("fmp4");
            final String ext = isFmp4 ? ".m4s" : ".ts";
            if (isFmp4) {
                Files.write(workingDir.resolve("init.mp4"), "fake-init-mp4".getBytes(StandardCharsets.UTF_8));
            }
            Files.write(workingDir.resolve(String.format("segment_%05d%s", startNumber, ext)),
                    ("seg-" + startNumber).getBytes(StandardCharsets.UTF_8));
            Files.write(workingDir.resolve(String.format("segment_%05d%s", startNumber + 1, ext)),
                    ("seg-" + (startNumber + 1)).getBytes(StandardCharsets.UTF_8));

            final FakeFfmpegProcess fakeProcess = new FakeFfmpegProcess();
            launchedProcesses.add(fakeProcess);
            return fakeProcess;
        };

        final Path mediaFile = Files.write(tempDir.resolve("movie.mkv"), new byte[256]);
        sampleMedia = new MediaItem();
        sampleMedia.setId(42L);
        sampleMedia.setTitle("Test Movie");
        sampleMedia.setFilePath(mediaFile.toString());
        sampleMedia.setDurationSeconds(600.0);

        final LocaflixMediaProperties mediaProperties = new LocaflixMediaProperties(
                List.of(), tempDir.resolve("scratch").toString(), 4_194_304L, false, 50, "", "https://api.themoviedb.org/3");
        final LocaflixTranscodeProperties transcodeProperties =
                new LocaflixTranscodeProperties(3.0, 60L, 3_000L, 15_000L, 4, "ffmpeg");

        transcodingService = new TranscodingService(
                mediaProperties,
                transcodeProperties,
                new FFmpegCommandBuilder(),
                hardwareEncoderDetector,
                mutableClock,
                fakeLauncher);
    }

    @AfterEach
    void tearDown() {
        transcodingService.shutdownAllSessions();
    }

    @Test
    void shouldRestartProcessWithSeekFlagsAndDestroyOldProcess_whenClientSeeksAheadAndBackward() {
        // Given
        when(hardwareEncoderDetector.detectBestH264Encoder()).thenReturn(HardwareEncoderDetector.ENCODER_SOFTWARE_FALLBACK);

        // When 1: initial request for segment 0 starts process #1
        final Path seg0 = transcodingService.ensureSegmentReady(
                sampleMedia, TranscodeMode.TRANSCODE, TranscodeQuality.P720,
                StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 0);
        assertThat(seg0).exists();
        // Sequential request for segment 1 should reuse process #1 without restart
        final Path seg1 = transcodingService.ensureSegmentReady(
                sampleMedia, TranscodeMode.TRANSCODE, TranscodeQuality.P720,
                StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 1);
        assertThat(seg1).exists();

        // When 2: jump forward to segment 30 (> frontier 1 + threshold 4) -> restart with -ss 90.000 -start_number 30
        final Path seg30 = transcodingService.ensureSegmentReady(
                sampleMedia, TranscodeMode.TRANSCODE, TranscodeQuality.P720,
                StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 30);
        assertThat(seg30).exists();

        // When 3: jump backward to segment 5 (< startSegment 30) -> restart with -ss 15.000 -start_number 5
        final Path seg5 = transcodingService.ensureSegmentReady(
                sampleMedia, TranscodeMode.TRANSCODE, TranscodeQuality.P720,
                StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "aac", 5);

        // Then
        assertThat(seg5).exists();
        assertThat(seg0).doesNotExist();

        assertThat(launchedCommands).hasSize(3);
        assertThat(launchedCommands.get(0)).doesNotContain("-ss");
        assertThat(launchedCommands.get(1)).containsSubsequence("-ss", "90.000");
        assertThat(launchedCommands.get(1)).containsSubsequence("-start_number", "30");
        assertThat(launchedCommands.get(2)).containsSubsequence("-ss", "15.000");
        assertThat(launchedCommands.get(2)).containsSubsequence("-start_number", "5");

        assertThat(launchedProcesses.get(0).wasDestroyed()).isTrue();
        assertThat(launchedProcesses.get(1).wasDestroyed()).isTrue();
        assertThat(launchedProcesses.get(2).wasDestroyed()).isFalse();

        final var key = new TranscodingService.TranscodeSessionKey(
                42L, TranscodeMode.TRANSCODE, TranscodeQuality.P720, StreamingDecisionService.SEGMENT_TYPE_MPEGTS);
        assertThat(transcodingService.getSessionRestartCount(key)).isEqualTo(2);
    }

    @Test
    void shouldReapSessionsIdleOver60SecondsAndDeleteScratchDirectory_whenReaperRuns() {
        // Given: active fMP4 remux session
        final Path initFile = transcodingService.ensureInitSegmentReady(
                sampleMedia, TranscodeMode.REMUX, TranscodeQuality.ORIGINAL,
                StreamingDecisionService.SEGMENT_TYPE_FMP4, "aac");
        final var key = new TranscodingService.TranscodeSessionKey(
                42L, TranscodeMode.REMUX, TranscodeQuality.ORIGINAL, StreamingDecisionService.SEGMENT_TYPE_FMP4);
        final Path sessionDir = transcodingService.getSessionDirectory(key);

        assertThat(initFile).exists();
        assertThat(sessionDir).exists();
        assertThat(transcodingService.activeSessionCount()).isEqualTo(1);

        // When: advance 59 seconds (still within 60s window) -> should NOT reap
        currentInstant.set(currentInstant.get().plusSeconds(59));
        final int reapedAt59s = transcodingService.reapIdleSessions();

        // Advance past 60s (61s total idle) -> should reap, destroy process, and delete scratch dir
        currentInstant.set(currentInstant.get().plusSeconds(2));
        final int reapedAt61s = transcodingService.reapIdleSessions();

        // Then
        assertThat(reapedAt59s).isZero();
        assertThat(reapedAt61s).isEqualTo(1);
        assertThat(transcodingService.activeSessionCount()).isZero();
        assertThat(launchedProcesses.getFirst().wasDestroyed()).isTrue();
        assertThat(sessionDir).doesNotExist();
    }

    private static int extractIntArg(final List<String> command, final String flag, final int fallback) {
        final int idx = command.indexOf(flag);
        if (idx >= 0 && idx + 1 < command.size()) {
            return Integer.parseInt(command.get(idx + 1));
        }
        return fallback;
    }

    private static final class FakeFfmpegProcess extends Process {

        private final CountDownLatch exitLatch = new CountDownLatch(1);
        private final AtomicBoolean destroyed = new AtomicBoolean(false);

        boolean wasDestroyed() {
            return destroyed.get();
        }

        @Override
        public OutputStream getOutputStream() {
            return OutputStream.nullOutputStream();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public InputStream getErrorStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public int waitFor() throws InterruptedException {
            exitLatch.await();
            return destroyed.get() ? 137 : 0;
        }

        @Override
        public int exitValue() {
            if (exitLatch.getCount() > 0) {
                throw new IllegalThreadStateException("Still running");
            }
            return destroyed.get() ? 137 : 0;
        }

        @Override
        public void destroy() {
            destroyed.set(true);
            exitLatch.countDown();
        }

        @Override
        public Process destroyForcibly() {
            destroy();
            return this;
        }

        @Override
        public boolean isAlive() {
            return exitLatch.getCount() > 0;
        }
    }
}
