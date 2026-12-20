package com.locaflix.server.dto;

import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.nio.file.Path;
import java.util.Objects;

@RecordBuilder
public record TranscodeCommandSpec(
        String ffmpegBinary,
        Path inputFile,
        Path outputDir,
        TranscodeMode mode,
        TranscodeQuality quality,
        String segmentType,
        String targetAudioCodec,
        String videoEncoder,
        int startSegmentIndex,
        double segmentDurationSeconds
) {
    public TranscodeCommandSpec {
        Objects.requireNonNull(inputFile, "inputFile must not be null");
        Objects.requireNonNull(outputDir, "outputDir must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(quality, "quality must not be null");
        ffmpegBinary = (ffmpegBinary == null || ffmpegBinary.isBlank()) ? "ffmpeg" : ffmpegBinary.trim();
        segmentType = (segmentType == null || segmentType.isBlank()) ? "mpegts" : segmentType.trim().toLowerCase();
        targetAudioCodec = (targetAudioCodec == null || targetAudioCodec.isBlank())
                ? "aac"
                : targetAudioCodec.trim().toLowerCase();
        videoEncoder = (videoEncoder == null || videoEncoder.isBlank()) ? "libx264" : videoEncoder.trim();
        if (startSegmentIndex < 0) {
            throw new IllegalArgumentException("startSegmentIndex must not be negative");
        }
        if (segmentDurationSeconds <= 0.0) {
            throw new IllegalArgumentException("segmentDurationSeconds must be positive");
        }
    }
}
