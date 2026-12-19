package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record ProbedSubtitleTrack(
        int streamIndex,
        String languageCode,
        String label,
        String codec
) {
    public ProbedSubtitleTrack {
        if (streamIndex < 0) {
            throw new IllegalArgumentException("streamIndex must not be negative");
        }
        Objects.requireNonNull(languageCode, "languageCode must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(codec, "codec must not be null");
    }
}
