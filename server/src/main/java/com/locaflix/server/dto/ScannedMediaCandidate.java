package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record ScannedMediaCandidate(
        Path absoluteFilePath,
        long fileSizeBytes,
        ParsedMediaFilename parsedFilename,
        NfoMetadata nfoMetadata,
        NfoMetadata seriesNfoMetadata,
        EnrichedMetadata enrichedMetadata,
        MediaProbeResult probeResult,
        String posterUrl,
        String backdropUrl,
        List<ExternalSubtitleCandidate> externalSubtitles
) {
    public ScannedMediaCandidate {
        Objects.requireNonNull(absoluteFilePath, "absoluteFilePath must not be null");
        Objects.requireNonNull(parsedFilename, "parsedFilename must not be null");
        Objects.requireNonNull(probeResult, "probeResult must not be null");
        externalSubtitles = externalSubtitles == null ? List.of() : List.copyOf(externalSubtitles);
    }

    public record ExternalSubtitleCandidate(
            String languageCode,
            String label,
            String codec,
            Path filePath
    ) {
        public ExternalSubtitleCandidate {
            Objects.requireNonNull(languageCode, "languageCode must not be null");
            Objects.requireNonNull(label, "label must not be null");
            Objects.requireNonNull(codec, "codec must not be null");
            Objects.requireNonNull(filePath, "filePath must not be null");
        }
    }
}
