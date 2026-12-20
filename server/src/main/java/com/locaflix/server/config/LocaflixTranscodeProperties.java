package com.locaflix.server.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "locaflix.transcode")
public record LocaflixTranscodeProperties(
        @DecimalMin("1.0") double segmentDurationSeconds,
        @Min(5) long idleTimeoutSeconds,
        @Min(500) long segmentWaitTimeoutMs,
        @Min(1000) long reaperIntervalMs,
        @Min(1) int seekAheadThresholdSegments,
        @NotBlank String ffmpegBinary
) {
    public static final double DEFAULT_SEGMENT_DURATION_SECONDS = 3.0;
    public static final long DEFAULT_IDLE_TIMEOUT_SECONDS = 60L;
    public static final long DEFAULT_SEGMENT_WAIT_TIMEOUT_MS = 15_000L;
    public static final long DEFAULT_REAPER_INTERVAL_MS = 15_000L;
    public static final int DEFAULT_SEEK_AHEAD_THRESHOLD = 4;
    public static final String DEFAULT_FFMPEG_BINARY = "ffmpeg";

    public LocaflixTranscodeProperties {
        segmentDurationSeconds = segmentDurationSeconds <= 0.0 ? DEFAULT_SEGMENT_DURATION_SECONDS : segmentDurationSeconds;
        idleTimeoutSeconds = idleTimeoutSeconds <= 0L ? DEFAULT_IDLE_TIMEOUT_SECONDS : idleTimeoutSeconds;
        segmentWaitTimeoutMs = segmentWaitTimeoutMs <= 0L ? DEFAULT_SEGMENT_WAIT_TIMEOUT_MS : segmentWaitTimeoutMs;
        reaperIntervalMs = reaperIntervalMs <= 0L ? DEFAULT_REAPER_INTERVAL_MS : reaperIntervalMs;
        seekAheadThresholdSegments = seekAheadThresholdSegments <= 0
                ? DEFAULT_SEEK_AHEAD_THRESHOLD
                : seekAheadThresholdSegments;
        ffmpegBinary = (ffmpegBinary == null || ffmpegBinary.isBlank()) ? DEFAULT_FFMPEG_BINARY : ffmpegBinary.trim();
    }
}
