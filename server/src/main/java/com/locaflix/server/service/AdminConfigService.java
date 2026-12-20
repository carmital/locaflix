package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixAppProperties;
import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixNetworkProperties;
import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.ServerSetting;
import com.locaflix.server.dto.AdminCacheClearResponse;
import com.locaflix.server.dto.AdminServerConfigDto;
import com.locaflix.server.dto.AdminServerConfigDtoBuilder;
import com.locaflix.server.dto.AdminServerConfigUpdateRequest;
import com.locaflix.server.dto.AdminSystemInfoDto;
import com.locaflix.server.dto.AdminSystemInfoDtoBuilder;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.ServerSettingRepository;
import com.locaflix.server.repository.UserRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminConfigService {

    public static final String MASKED_SECRET = "********";
    public static final String DEFAULT_HW_ACCEL_MODE = "auto";
    public static final Set<String> ALLOWED_HW_ACCEL_MODES = Set.of(
            "auto",
            HardwareEncoderDetector.ENCODER_NVENC,
            HardwareEncoderDetector.ENCODER_QSV,
            HardwareEncoderDetector.ENCODER_AMF,
            HardwareEncoderDetector.ENCODER_VIDEOTOOLBOX,
            HardwareEncoderDetector.ENCODER_VAAPI,
            HardwareEncoderDetector.ENCODER_SOFTWARE_FALLBACK);

    private static final String KEY_SERVER_NAME = "app.serverName";
    private static final String KEY_LIBRARY_PATHS = "media.libraryPaths";
    private static final String KEY_SCRATCH_DIR = "media.scratchDir";
    private static final String KEY_DIRECT_PLAY_CHUNK_BYTES = "media.directPlayChunkBytes";
    private static final String KEY_WATCH_ENABLED = "media.watchEnabled";
    private static final String KEY_SCAN_BATCH_SIZE = "media.scanBatchSize";
    private static final String KEY_TMDB_BASE_URL = "media.tmdbBaseUrl";
    private static final String KEY_FFMPEG_BINARY = "transcode.ffmpegBinary";
    private static final String KEY_HW_ACCEL_MODE = "transcode.hardwareAccelerationMode";
    private static final String KEY_SEGMENT_DURATION_SECONDS = "transcode.segmentDurationSeconds";
    private static final String KEY_IDLE_TIMEOUT_SECONDS = "transcode.idleTimeoutSeconds";
    private static final String KEY_SEGMENT_WAIT_TIMEOUT_MS = "transcode.segmentWaitTimeoutMs";
    private static final String KEY_SEEK_AHEAD_THRESHOLD = "transcode.seekAheadThresholdSegments";
    private static final String KEY_MDNS_ENABLED = "network.mdnsEnabled";
    private static final String KEY_MDNS_SERVICE_NAME = "network.mdnsServiceName";
    private static final String KEY_LOCAL_SERVER_URL = "network.localServerUrl";
    private static final String KEY_REMOTE_SERVER_URL = "network.remoteServerUrl";
    private static final String KEY_ALLOWED_ORIGINS = "network.allowedOrigins";
    private static final String KEY_JWT_EXPIRATION_SECONDS = "security.jwtExpirationSeconds";
    private static final String KEY_REFRESH_EXPIRATION_SECONDS = "security.refreshExpirationSeconds";
    private static final String KEY_STREAM_TOKEN_EXPIRATION_SECONDS = "security.streamTokenExpirationSeconds";
    private static final String KEY_LOGIN_RATE_LIMIT_MAX = "security.loginRateLimitMaxAttempts";
    private static final String KEY_LOGIN_RATE_LIMIT_WINDOW = "security.loginRateLimitWindowSeconds";

    private static final List<String> CLEARABLE_CACHE_SUBDIRS = List.of("artwork", "storyboards", "subtitles");

    private final LocaflixAppProperties appProperties;
    private final LocaflixMediaProperties mediaProperties;
    private final LocaflixTranscodeProperties transcodeProperties;
    private final LocaflixNetworkProperties networkProperties;
    private final LocaflixSecurityProperties securityProperties;
    private final ServerSettingRepository serverSettingRepository;
    private final MediaItemRepository mediaItemRepository;
    private final UserRepository userRepository;
    private final HardwareEncoderDetector hardwareEncoderDetector;
    private final TranscodingService transcodingService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminServerConfigDto getEffectiveConfig() {
        final List<ServerSetting> persisted = serverSettingRepository.findAll();
        return assembleConfig(persisted);
    }

    @Transactional
    public AdminServerConfigDto updateConfig(
            final AdminServerConfigUpdateRequest request,
            final String updatedBy) {
        validateUpdateRequest(request);

        final Instant now = Instant.now(clock);
        final String actor = (updatedBy == null || updatedBy.isBlank()) ? "admin" : updatedBy.trim();

        final Map<String, String> entries = new LinkedHashMap<>();
        entries.put(KEY_SERVER_NAME, request.serverName().trim());
        entries.put(KEY_LIBRARY_PATHS, serializeList(sanitizePaths(request.libraryPaths())));
        entries.put(KEY_SCRATCH_DIR, request.scratchDir().trim());
        entries.put(KEY_DIRECT_PLAY_CHUNK_BYTES, Long.toString(request.directPlayChunkBytes()));
        entries.put(KEY_WATCH_ENABLED, Boolean.toString(request.watchEnabled()));
        entries.put(KEY_SCAN_BATCH_SIZE, Integer.toString(request.scanBatchSize()));
        entries.put(KEY_TMDB_BASE_URL, request.tmdbBaseUrl().trim());
        entries.put(KEY_FFMPEG_BINARY, request.ffmpegBinary().trim());
        entries.put(KEY_HW_ACCEL_MODE, request.hardwareAccelerationMode().trim().toLowerCase(Locale.ROOT));
        entries.put(KEY_SEGMENT_DURATION_SECONDS, Double.toString(request.segmentDurationSeconds()));
        entries.put(KEY_IDLE_TIMEOUT_SECONDS, Long.toString(request.idleTimeoutSeconds()));
        entries.put(KEY_SEGMENT_WAIT_TIMEOUT_MS, Long.toString(request.segmentWaitTimeoutMs()));
        entries.put(KEY_SEEK_AHEAD_THRESHOLD, Integer.toString(request.seekAheadThresholdSegments()));
        entries.put(KEY_MDNS_ENABLED, Boolean.toString(request.mdnsEnabled()));
        entries.put(KEY_MDNS_SERVICE_NAME, request.mdnsServiceName().trim());
        entries.put(KEY_LOCAL_SERVER_URL, request.localServerUrl().trim());
        entries.put(KEY_REMOTE_SERVER_URL, request.remoteServerUrl().trim());
        entries.put(KEY_ALLOWED_ORIGINS, serializeList(sanitizeList(request.allowedOrigins())));
        entries.put(KEY_JWT_EXPIRATION_SECONDS, Long.toString(request.jwtExpirationSeconds()));
        entries.put(KEY_REFRESH_EXPIRATION_SECONDS, Long.toString(request.refreshExpirationSeconds()));
        entries.put(KEY_STREAM_TOKEN_EXPIRATION_SECONDS, Long.toString(request.streamTokenExpirationSeconds()));
        entries.put(KEY_LOGIN_RATE_LIMIT_MAX, Integer.toString(request.loginRateLimitMaxAttempts()));
        entries.put(KEY_LOGIN_RATE_LIMIT_WINDOW, Long.toString(request.loginRateLimitWindowSeconds()));

        final List<ServerSetting> settings = entries.entrySet().stream()
                .map(e -> new ServerSetting(e.getKey(), e.getValue(), actor, now))
                .toList();
        serverSettingRepository.saveAll(settings);

        log.info("Admin updated server configuration actor={} keysUpdated={}", actor, settings.size());
        return assembleConfig(settings);
    }

    @Transactional
    public AdminServerConfigDto resetConfig(final String requestedBy) {
        serverSettingRepository.deleteAll();
        log.info("Admin reset server configuration overrides to startup defaults actor={}", requestedBy);
        return assembleConfig(List.of());
    }

    public AdminSystemInfoDto getSystemInfo() {
        final AdminServerConfigDto config = getEffectiveConfig();
        final long mediaCount = mediaItemRepository.count();
        final long userCount = userRepository.count();

        final Path scratchRoot = Path.of(config.scratchDir()).toAbsolutePath().normalize();
        final long scratchBytes = computeDirectoryBytes(scratchRoot);
        final long artworkBytes = computeDirectoryBytes(scratchRoot.resolve("artwork"));
        final long storyboardBytes = computeDirectoryBytes(scratchRoot.resolve("storyboards"));

        return AdminSystemInfoDtoBuilder.builder()
                .serverName(config.serverName())
                .serverVersion(appProperties.version())
                .javaVersion(System.getProperty("java.version", "25"))
                .osName(System.getProperty("os.name", "unknown"))
                .osArch(System.getProperty("os.arch", "unknown"))
                .virtualThreadsActive(Thread.currentThread().isVirtual())
                .activeEncoder(hardwareEncoderDetector.detectBestH264Encoder())
                .activeTranscodeSessions(transcodingService.activeSessionCount())
                .totalMediaItems(mediaCount)
                .totalUsers(userCount)
                .scratchDir(config.scratchDir())
                .scratchBytesUsed(scratchBytes)
                .artworkCacheBytesUsed(artworkBytes)
                .storyboardCacheBytesUsed(storyboardBytes)
                .serverTime(Instant.now(clock))
                .build();
    }

    public AdminCacheClearResponse clearScratchCache(final String requestedBy) {
        final AdminServerConfigDto config = getEffectiveConfig();
        final Path scratchRoot = Path.of(config.scratchDir()).toAbsolutePath().normalize();
        int deletedFiles = 0;
        long reclaimedBytes = 0L;

        for (final String subdir : CLEARABLE_CACHE_SUBDIRS) {
            final Path targetDir = scratchRoot.resolve(subdir).normalize();
            if (!targetDir.startsWith(scratchRoot) || !Files.isDirectory(targetDir)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(targetDir)) {
                final List<Path> files = walk
                        .filter(Files::isRegularFile)
                        .toList();
                for (final Path file : files) {
                    final Path normalized = file.toAbsolutePath().normalize();
                    if (!normalized.startsWith(scratchRoot)) {
                        continue;
                    }
                    try {
                        final long size = Files.size(normalized);
                        if (Files.deleteIfExists(normalized)) {
                            deletedFiles++;
                            reclaimedBytes += size;
                        }
                    } catch (final IOException ex) {
                        log.debug("Unable to delete cache file path={}: {}", normalized, ex.getMessage());
                    }
                }
            } catch (final IOException ex) {
                log.debug("Unable to scan cache dir={}: {}", targetDir, ex.getMessage());
            }
        }

        final Instant now = Instant.now(clock);
        log.info("Admin cleared scratch cache actor={} deletedFiles={} reclaimedBytes={}",
                requestedBy, deletedFiles, reclaimedBytes);
        return new AdminCacheClearResponse(deletedFiles, reclaimedBytes, now);
    }

    private AdminServerConfigDto assembleConfig(final List<ServerSetting> persisted) {
        final Map<String, String> overrides = persisted.stream()
                .collect(Collectors.toMap(ServerSetting::getSettingKey, ServerSetting::getSettingValue, (a, b) -> b));

        final ServerSetting latest = persisted.stream()
                .max(Comparator.comparing(ServerSetting::getUpdatedAt))
                .orElse(null);

        return AdminServerConfigDtoBuilder.builder()
                .serverName(overrides.getOrDefault(KEY_SERVER_NAME, appProperties.serverName()))
                .libraryPaths(parseListOrDefault(overrides.get(KEY_LIBRARY_PATHS), mediaProperties.libraryPaths()))
                .scratchDir(overrides.getOrDefault(KEY_SCRATCH_DIR, mediaProperties.scratchDir()))
                .directPlayChunkBytes(parseLongOrDefault(
                        overrides.get(KEY_DIRECT_PLAY_CHUNK_BYTES), mediaProperties.directPlayChunkBytes()))
                .watchEnabled(parseBooleanOrDefault(overrides.get(KEY_WATCH_ENABLED), mediaProperties.watchEnabled()))
                .scanBatchSize(parseIntOrDefault(overrides.get(KEY_SCAN_BATCH_SIZE), mediaProperties.scanBatchSize()))
                .tmdbConfigured(mediaProperties.isTmdbEnabled())
                .tmdbBaseUrl(overrides.getOrDefault(KEY_TMDB_BASE_URL, mediaProperties.tmdbBaseUrl()))
                .ffmpegBinary(overrides.getOrDefault(KEY_FFMPEG_BINARY, transcodeProperties.ffmpegBinary()))
                .hardwareAccelerationMode(overrides.getOrDefault(KEY_HW_ACCEL_MODE, DEFAULT_HW_ACCEL_MODE))
                .segmentDurationSeconds(parseDoubleOrDefault(
                        overrides.get(KEY_SEGMENT_DURATION_SECONDS), transcodeProperties.segmentDurationSeconds()))
                .idleTimeoutSeconds(parseLongOrDefault(
                        overrides.get(KEY_IDLE_TIMEOUT_SECONDS), transcodeProperties.idleTimeoutSeconds()))
                .segmentWaitTimeoutMs(parseLongOrDefault(
                        overrides.get(KEY_SEGMENT_WAIT_TIMEOUT_MS), transcodeProperties.segmentWaitTimeoutMs()))
                .seekAheadThresholdSegments(parseIntOrDefault(
                        overrides.get(KEY_SEEK_AHEAD_THRESHOLD), transcodeProperties.seekAheadThresholdSegments()))
                .mdnsEnabled(parseBooleanOrDefault(overrides.get(KEY_MDNS_ENABLED), networkProperties.mdnsEnabled()))
                .mdnsServiceName(overrides.getOrDefault(KEY_MDNS_SERVICE_NAME, networkProperties.mdnsServiceName()))
                .localServerUrl(overrides.getOrDefault(KEY_LOCAL_SERVER_URL, securityProperties.localServerUrl()))
                .remoteServerUrl(overrides.getOrDefault(KEY_REMOTE_SERVER_URL, securityProperties.remoteServerUrl()))
                .allowedOrigins(parseListOrDefault(overrides.get(KEY_ALLOWED_ORIGINS), securityProperties.allowedOrigins()))
                .jwtExpirationSeconds(parseLongOrDefault(
                        overrides.get(KEY_JWT_EXPIRATION_SECONDS), securityProperties.jwtExpirationSeconds()))
                .refreshExpirationSeconds(parseLongOrDefault(
                        overrides.get(KEY_REFRESH_EXPIRATION_SECONDS), securityProperties.refreshExpirationSeconds()))
                .streamTokenExpirationSeconds(parseLongOrDefault(
                        overrides.get(KEY_STREAM_TOKEN_EXPIRATION_SECONDS), securityProperties.streamTokenExpirationSeconds()))
                .loginRateLimitMaxAttempts(parseIntOrDefault(
                        overrides.get(KEY_LOGIN_RATE_LIMIT_MAX), securityProperties.loginRateLimitMaxAttempts()))
                .loginRateLimitWindowSeconds(parseLongOrDefault(
                        overrides.get(KEY_LOGIN_RATE_LIMIT_WINDOW), securityProperties.loginRateLimitWindowSeconds()))
                .jwtSecretMasked(MASKED_SECRET)
                .hasPersistedOverrides(!persisted.isEmpty())
                .lastUpdatedAt(latest != null ? latest.getUpdatedAt() : null)
                .lastUpdatedBy(latest != null ? latest.getUpdatedBy() : null)
                .build();
    }

    private static void validateUpdateRequest(final AdminServerConfigUpdateRequest request) {
        final String normalizedHw = request.hardwareAccelerationMode().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_HW_ACCEL_MODES.contains(normalizedHw)) {
            throw new IllegalArgumentException(
                    "Unsupported hardwareAccelerationMode: " + request.hardwareAccelerationMode());
        }
        validatePathNoTraversal("scratchDir", request.scratchDir());
        for (final String path : request.libraryPaths()) {
            if (path != null && !path.isBlank()) {
                validatePathNoTraversal("libraryPath", path);
            }
        }
        if (request.ffmpegBinary().contains("..") || request.ffmpegBinary().contains("\n") || request.ffmpegBinary().contains("\r")) {
            throw new IllegalArgumentException("Invalid ffmpegBinary path.");
        }
    }

    private static void validatePathNoTraversal(final String fieldName, final String rawPath) {
        final String trimmed = rawPath.trim();
        if (trimmed.contains("\0") || trimmed.contains("\n") || trimmed.contains("\r")) {
            throw new IllegalArgumentException("Invalid characters in " + fieldName);
        }
        for (final String segment : trimmed.replace('\\', '/').split("/")) {
            if ("..".equals(segment)) {
                throw new IllegalArgumentException("Path traversal ('..') is not permitted in " + fieldName);
            }
        }
    }

    private static List<String> sanitizePaths(final List<String> raw) {
        return sanitizeList(raw);
    }

    private static List<String> sanitizeList(final List<String> raw) {
        final List<String> cleaned = new ArrayList<>();
        for (final String item : raw) {
            if (item != null && !item.isBlank()) {
                cleaned.add(item.trim());
            }
        }
        return List.copyOf(cleaned);
    }

    private static String serializeList(final List<String> values) {
        return String.join("\n", values);
    }

    private static List<String> parseListOrDefault(final String raw, final List<String> fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw.isBlank()) {
            return List.of();
        }
        return raw.lines()
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }

    private static long parseLongOrDefault(final String raw, final long fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (final NumberFormatException _) {
            return fallback;
        }
    }

    private static int parseIntOrDefault(final String raw, final int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (final NumberFormatException _) {
            return fallback;
        }
    }

    private static double parseDoubleOrDefault(final String raw, final double fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (final NumberFormatException _) {
            return fallback;
        }
    }

    private static boolean parseBooleanOrDefault(final String raw, final boolean fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return Boolean.parseBoolean(raw.trim());
    }

    private static long computeDirectoryBytes(final Path dir) {
        if (!Files.isDirectory(dir)) {
            return 0L;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk
                    .filter(Files::isRegularFile)
                    .mapToLong(file -> {
                        try {
                            return Files.size(file);
                        } catch (final IOException _) {
                            return 0L;
                        }
                    })
                    .sum();
        } catch (final IOException _) {
            return 0L;
        }
    }
}
