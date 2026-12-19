package com.locaflix.server.dto;

import com.locaflix.server.domain.HdrFormat;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record MediaProbeResult(
        String containerFormat,
        String videoCodec,
        HdrFormat hdrFormat,
        String audioCodec,
        int audioChannels,
        int width,
        int height,
        String resolutionBadge,
        double durationSeconds,
        long bitrateBps,
        List<ProbedSubtitleTrack> embeddedSubtitles
) {
    public MediaProbeResult {
        Objects.requireNonNull(containerFormat, "containerFormat must not be null");
        Objects.requireNonNull(videoCodec, "videoCodec must not be null");
        Objects.requireNonNull(hdrFormat, "hdrFormat must not be null");
        Objects.requireNonNull(audioCodec, "audioCodec must not be null");
        Objects.requireNonNull(resolutionBadge, "resolutionBadge must not be null");
        embeddedSubtitles = embeddedSubtitles == null ? List.of() : List.copyOf(embeddedSubtitles);
    }
}
