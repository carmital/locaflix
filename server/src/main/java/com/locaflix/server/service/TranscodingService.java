package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.TranscodeCommandSpec;
import com.locaflix.server.dto.TranscodeCommandSpecBuilder;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.exception.TranscodeException;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TranscodingService {

    private static final long POLL_INTERVAL_MS = 25L;
    private static final Pattern SEGMENT_INDEX_PATTERN = Pattern.compile("^segment_(\\d+)\\.(?:m4s|ts)$");

    public record TranscodeSessionKey(
            Long mediaId,
            TranscodeMode mode,
            TranscodeQuality quality,
            String segmentType
    ) {
        public TranscodeSessionKey {
            Objects.requireNonNull(mediaId, "mediaId must not be null");
            Objects.requireNonNull(mode, "mode must not be null");
            Objects.requireNonNull(quality, "quality must not be null");
            segmentType = VodPlaylistGenerator.normalizeSegmentType(mode, segmentType);
        }

        public String sessionDirName() {
            return "media-" + mediaId + "-" + mode.queryValue() + "-" + quality.profileName() + "-" + segmentType;
        }

        public String segmentExtension() {
            return StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(segmentType) ? ".m4s" : ".ts";
        }
    }

    private final LocaflixMediaProperties mediaProperties;
    private final LocaflixTranscodeProperties transcodeProperties;
    private final FFmpegCommandBuilder commandBuilder;
    private final HardwareEncoderDetector hardwareEncoderDetector;
    private final Clock clock;
    private final TranscodeProcessLauncher processLauncher;

    private final ConcurrentHashMap<TranscodeSessionKey, ManagedTranscodeSession> sessions = new ConcurrentHashMap<>();

    @Autowired
    public TranscodingService(
            final LocaflixMediaProperties mediaProperties,
            final LocaflixTranscodeProperties transcodeProperties,
            final FFmpegCommandBuilder commandBuilder,
            final HardwareEncoderDetector hardwareEncoderDetector,
            final Clock clock) {
        this(mediaProperties, transcodeProperties, commandBuilder, hardwareEncoderDetector, clock,
                TranscodeProcessLauncher.defaultLauncher());
    }

    public TranscodingService(
            final LocaflixMediaProperties mediaProperties,
            final LocaflixTranscodeProperties transcodeProperties,
            final FFmpegCommandBuilder commandBuilder,
            final HardwareEncoderDetector hardwareEncoderDetector,
            final Clock clock,
            final TranscodeProcessLauncher processLauncher) {
        this.mediaProperties = mediaProperties;
        this.transcodeProperties = transcodeProperties;
        this.commandBuilder = commandBuilder;
        this.hardwareEncoderDetector = hardwareEncoderDetector;
        this.clock = clock;
        this.processLauncher = processLauncher;
    }

    public Path ensureInitSegmentReady(
            final MediaItem item,
            final TranscodeMode mode,
            final TranscodeQuality quality,
            final String segmentType,
            final String targetAudioCodec) {
        final String normalizedSegmentType = VodPlaylistGenerator.normalizeSegmentType(mode, segmentType);
        if (!StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(normalizedSegmentType)) {
            throw new IllegalArgumentException("init.mp4 is only valid for fMP4 HLS streams");
        }

        final TranscodeSessionKey key = new TranscodeSessionKey(item.getId(), mode, quality, normalizedSegmentType);
        final ManagedTranscodeSession session = getOrCreateSession(key);
        session.touch(Instant.now(clock));

        final Path initFile = resolveSessionFile(session.outputDir(), VodPlaylistGenerator.INIT_FILENAME);
        if (isNonEmptyFile(initFile)) {
            return initFile;
        }

        synchronized (session.monitor()) {
            if (!isNonEmptyFile(initFile) && !session.isRunning()) {
                startOrRestartProcess(session, item, targetAudioCodec, 0);
            }
        }

        return awaitFileReady(session, initFile, null);
    }

    public Path ensureSegmentReady(
            final MediaItem item,
            final TranscodeMode mode,
            final TranscodeQuality quality,
            final String segmentType,
            final String targetAudioCodec,
            final int segmentIndex) {
        if (segmentIndex < 0) {
            throw new IllegalArgumentException("segmentIndex must not be negative");
        }

        final String normalizedSegmentType = VodPlaylistGenerator.normalizeSegmentType(mode, segmentType);
        final TranscodeSessionKey key = new TranscodeSessionKey(item.getId(), mode, quality, normalizedSegmentType);
        final ManagedTranscodeSession session = getOrCreateSession(key);
        session.touch(Instant.now(clock));

        final String segmentFilename = VodPlaylistGenerator.formatSegmentFilename(segmentIndex, key.segmentExtension());
        final Path segmentFile = resolveSessionFile(session.outputDir(), segmentFilename);
        final Path nextSegmentFile = resolveSessionFile(
                session.outputDir(),
                VodPlaylistGenerator.formatSegmentFilename(segmentIndex + 1, key.segmentExtension()));

        if (isSegmentImmediatelyReadable(session, segmentFile, nextSegmentFile)) {
            return segmentFile;
        }

        synchronized (session.monitor()) {
            if (!isSegmentImmediatelyReadable(session, segmentFile, nextSegmentFile)) {
                if (needsProcessStartOrSeekRestart(session, segmentIndex)) {
                    log.info("Starting/seeking transcode session={} targetSegment={} previousStart={}",
                            key.sessionDirName(), segmentIndex, session.startSegmentIndex());
                    stopProcessOnly(session);
                    cleanSegmentFiles(session.outputDir());
                    startOrRestartProcess(session, item, targetAudioCodec, segmentIndex);
                }
            }
        }

        return awaitFileReady(session, segmentFile, nextSegmentFile);
    }

    @Scheduled(fixedDelayString = "${locaflix.transcode.reaper-interval-ms:15000}")
    public int reapIdleSessions() {
        final Instant now = Instant.now(clock);
        final long idleThresholdSeconds = transcodeProperties.idleTimeoutSeconds();
        int reapedCount = 0;

        for (final Map.Entry<TranscodeSessionKey, ManagedTranscodeSession> entry : sessions.entrySet()) {
            final ManagedTranscodeSession session = entry.getValue();
            final long idleSeconds = Duration.between(session.lastAccessedAt(), now).toSeconds();
            if (idleSeconds > idleThresholdSeconds && sessions.remove(entry.getKey(), session)) {
                log.info("Reaping idle transcode session={} idleSeconds={}",
                        entry.getKey().sessionDirName(), idleSeconds);
                terminateAndCleanup(session);
                reapedCount++;
            }
        }
        return reapedCount;
    }

    @PreDestroy
    public void shutdownAllSessions() {
        for (final Map.Entry<TranscodeSessionKey, ManagedTranscodeSession> entry : sessions.entrySet()) {
            if (sessions.remove(entry.getKey(), entry.getValue())) {
                terminateAndCleanup(entry.getValue());
            }
        }
    }

    public int activeSessionCount() {
        return sessions.size();
    }

    public int getSessionRestartCount(final TranscodeSessionKey key) {
        final ManagedTranscodeSession session = sessions.get(key);
        return session == null ? 0 : session.restartCount();
    }

    public Path getSessionDirectory(final TranscodeSessionKey key) {
        final ManagedTranscodeSession session = sessions.get(key);
        return session == null ? null : session.outputDir();
    }

    private ManagedTranscodeSession getOrCreateSession(final TranscodeSessionKey key) {
        return sessions.computeIfAbsent(key, sessionKey -> {
            final Path sessionDir = resolveScratchRoot().resolve(sessionKey.sessionDirName()).normalize();
            if (!sessionDir.startsWith(resolveScratchRoot())) {
                throw new IllegalArgumentException("Invalid transcode session path");
            }
            try {
                Files.createDirectories(sessionDir);
            } catch (final IOException ex) {
                throw new TranscodeException("Unable to initialize transcode scratch directory", ex);
            }
            return new ManagedTranscodeSession(sessionKey, sessionDir, Instant.now(clock));
        });
    }

    private boolean needsProcessStartOrSeekRestart(
            final ManagedTranscodeSession session,
            final int requestedSegmentIndex) {
        if (!session.hasStartedOnce()) {
            return true;
        }
        if (requestedSegmentIndex < session.startSegmentIndex()) {
            return true;
        }
        final int frontier = Math.max(
                session.startSegmentIndex(),
                findHighestGeneratedSegmentIndex(session.outputDir()));
        if (requestedSegmentIndex > frontier + transcodeProperties.seekAheadThresholdSegments()) {
            return true;
        }
        return !session.isRunning()
                && !isNonEmptyFile(resolveSessionFile(
                        session.outputDir(),
                        VodPlaylistGenerator.formatSegmentFilename(
                                requestedSegmentIndex, session.key().segmentExtension())));
    }

    private void startOrRestartProcess(
            final ManagedTranscodeSession session,
            final MediaItem item,
            final String targetAudioCodec,
            final int startSegmentIndex) {
        final Path inputPath = Path.of(item.getFilePath()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(inputPath)) {
            throw new ResourceNotFoundException("Media source file not found for transcoding: mediaId=" + item.getId());
        }

        final String videoEncoder = session.key().mode() == TranscodeMode.TRANSCODE
                ? hardwareEncoderDetector.detectBestH264Encoder()
                : "copy";

        final TranscodeCommandSpec spec = TranscodeCommandSpecBuilder.builder()
                .ffmpegBinary(transcodeProperties.ffmpegBinary())
                .inputFile(inputPath)
                .outputDir(session.outputDir())
                .mode(session.key().mode())
                .quality(session.key().quality())
                .segmentType(session.key().segmentType())
                .targetAudioCodec(targetAudioCodec)
                .videoEncoder(videoEncoder)
                .startSegmentIndex(startSegmentIndex)
                .segmentDurationSeconds(transcodeProperties.segmentDurationSeconds())
                .build();

        final List<String> command = commandBuilder.buildCommand(spec);
        final Process process;
        try {
            process = processLauncher.start(command, session.outputDir());
        } catch (final IOException ex) {
            throw new TranscodeException("Failed to start FFmpeg transcode process: " + ex.getMessage(), ex);
        }

        final long generation = session.markProcessStarted(process, startSegmentIndex);
        final Thread supervisor = Thread.ofVirtual()
                .name("transcode-" + session.key().sessionDirName() + "-g" + generation)
                .start(() -> superviseProcess(session, process, generation));
        session.setSupervisorThread(supervisor);
    }

    private void superviseProcess(
            final ManagedTranscodeSession session,
            final Process process,
            final long generation) {
        int exitCode = -1;
        String stderr = "";
        try (var scope = StructuredTaskScope.open(
                StructuredTaskScope.Joiner.<Object>awaitAllSuccessfulOrThrow(),
                cfg -> cfg.withName("ffmpeg-" + session.key().sessionDirName()))) {
            final var stdoutTask = scope.fork(() -> drainStream(process.getInputStream()));
            final var stderrTask = scope.fork(() -> drainStream(process.getErrorStream()));
            final var waitTask = scope.fork(() -> process.waitFor());

            scope.join();
            stdoutTask.get();
            stderr = stderrTask.get();
            exitCode = waitTask.get();
        } catch (final InterruptedException _) {
            Thread.currentThread().interrupt();
        } catch (final StructuredTaskScope.FailedException ex) {
            log.debug("FFmpeg supervisor stopped session={} cause={}",
                    session.key().sessionDirName(),
                    ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
            session.markProcessFinished(generation, exitCode, stderr);
        }
    }

    private Path awaitFileReady(
            final ManagedTranscodeSession session,
            final Path targetFile,
            final Path nextSegmentFile) {
        final long deadlineNanos = System.nanoTime()
                + Duration.ofMillis(transcodeProperties.segmentWaitTimeoutMs()).toNanos();
        long previousSize = -1L;

        while (System.nanoTime() < deadlineNanos) {
            session.touch(Instant.now(clock));

            final long currentSize = fileSizeOrMinusOne(targetFile);
            if (currentSize > 0L) {
                final boolean nextReady = nextSegmentFile != null && fileSizeOrMinusOne(nextSegmentFile) > 0L;
                final boolean processFinished = !session.isRunning();
                final boolean sizeStabilized = previousSize == currentSize;
                if (nextReady || processFinished || sizeStabilized) {
                    return targetFile;
                }
                previousSize = currentSize;
            } else if (!session.isRunning()) {
                final Integer exitCode = session.lastExitCode();
                if (exitCode != null && exitCode != 0) {
                    throw new TranscodeException(
                            "FFmpeg exited with status " + exitCode + " before generating " + targetFile.getFileName());
                }
            }

            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (final InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new TranscodeException("Interrupted while waiting for HLS segment", ex);
            }
        }

        throw new TranscodeException("Timed out waiting for HLS file " + targetFile.getFileName());
    }

    private void stopProcessOnly(final ManagedTranscodeSession session) {
        final Process activeProcess = session.activeProcess();
        final Thread supervisorThread = session.supervisorThread();
        if (activeProcess != null && activeProcess.isAlive()) {
            activeProcess.destroyForcibly();
        }
        if (supervisorThread != null) {
            supervisorThread.interrupt();
            try {
                supervisorThread.join(1_000L);
            } catch (final InterruptedException _) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void terminateAndCleanup(final ManagedTranscodeSession session) {
        synchronized (session.monitor()) {
            stopProcessOnly(session);
            deleteDirectoryRecursively(session.outputDir());
        }
    }

    private Path resolveScratchRoot() {
        return Path.of(mediaProperties.scratchDir()).toAbsolutePath().normalize().resolve("hls").normalize();
    }

    private static Path resolveSessionFile(final Path sessionDir, final String filename) {
        final Path resolved = sessionDir.resolve(filename).normalize();
        if (!resolved.startsWith(sessionDir.normalize())) {
            throw new IllegalArgumentException("Invalid segment path: " + filename);
        }
        return resolved;
    }

    private static boolean isSegmentImmediatelyReadable(
            final ManagedTranscodeSession session,
            final Path segmentFile,
            final Path nextSegmentFile) {
        if (!isNonEmptyFile(segmentFile)) {
            return false;
        }
        return !session.isRunning() || isNonEmptyFile(nextSegmentFile);
    }

    private static boolean isNonEmptyFile(final Path file) {
        return fileSizeOrMinusOne(file) > 0L;
    }

    private static long fileSizeOrMinusOne(final Path file) {
        try {
            return Files.isRegularFile(file) ? Files.size(file) : -1L;
        } catch (final IOException _) {
            return -1L;
        }
    }

    private static int findHighestGeneratedSegmentIndex(final Path sessionDir) {
        int highest = -1;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(sessionDir)) {
            for (final Path entry : stream) {
                final Matcher matcher = SEGMENT_INDEX_PATTERN.matcher(entry.getFileName().toString());
                if (matcher.matches()) {
                    highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
                }
            }
        } catch (final IOException _) {
            return -1;
        }
        return highest;
    }

    private static void cleanSegmentFiles(final Path sessionDir) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(sessionDir)) {
            for (final Path entry : stream) {
                final String name = entry.getFileName().toString();
                if (SEGMENT_INDEX_PATTERN.matcher(name).matches() || "live.m3u8".equals(name)) {
                    Files.deleteIfExists(entry);
                }
            }
        } catch (final IOException ex) {
            log.debug("Unable to clean stale segment files in {}: {}", sessionDir, ex.getMessage());
        }
    }

    private static void deleteDirectoryRecursively(final Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (final IOException ex) {
                    log.debug("Failed to delete scratch path {}: {}", path, ex.getMessage());
                }
            });
        } catch (final IOException ex) {
            log.debug("Failed to walk scratch dir {}: {}", dir, ex.getMessage());
        }
    }

    private static String drainStream(final InputStream inputStream) throws IOException {
        try (InputStream stream = inputStream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static final class ManagedTranscodeSession {

        private final TranscodeSessionKey key;
        private final Path outputDir;
        private final Object monitor = new Object();
        private final AtomicLong generation = new AtomicLong(0L);
        private final AtomicInteger restartCount = new AtomicInteger(0);

        private volatile Instant lastAccessedAt;
        private volatile int startSegmentIndex = -1;
        private volatile boolean running;
        private volatile Process activeProcess;
        private volatile Thread supervisorThread;
        private volatile Integer lastExitCode;
        private volatile String lastStderr;

        ManagedTranscodeSession(
                final TranscodeSessionKey key,
                final Path outputDir,
                final Instant createdAt) {
            this.key = key;
            this.outputDir = outputDir;
            this.lastAccessedAt = createdAt;
        }

        TranscodeSessionKey key() {
            return key;
        }

        Path outputDir() {
            return outputDir;
        }

        Object monitor() {
            return monitor;
        }

        Instant lastAccessedAt() {
            return lastAccessedAt;
        }

        void touch(final Instant now) {
            this.lastAccessedAt = now;
        }

        int startSegmentIndex() {
            return startSegmentIndex;
        }

        boolean hasStartedOnce() {
            return generation.get() > 0L;
        }

        int restartCount() {
            return restartCount.get();
        }

        boolean isRunning() {
            return running;
        }

        Process activeProcess() {
            return activeProcess;
        }

        Thread supervisorThread() {
            return supervisorThread;
        }

        void setSupervisorThread(final Thread supervisorThread) {
            this.supervisorThread = supervisorThread;
        }

        Integer lastExitCode() {
            return lastExitCode;
        }

        long markProcessStarted(final Process process, final int startSegment) {
            final long gen = generation.incrementAndGet();
            if (gen > 1L) {
                restartCount.incrementAndGet();
            }
            this.activeProcess = process;
            this.startSegmentIndex = startSegment;
            this.lastExitCode = null;
            this.lastStderr = null;
            this.running = true;
            return gen;
        }

        void markProcessFinished(final long finishedGeneration, final int exitCode, final String stderr) {
            if (generation.get() == finishedGeneration) {
                this.lastExitCode = exitCode;
                this.lastStderr = stderr;
                this.running = false;
            }
        }
    }
}
