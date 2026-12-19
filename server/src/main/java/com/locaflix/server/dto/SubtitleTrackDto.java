package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record SubtitleTrackDto(
        Long id,
        int streamIndex,
        String languageCode,
        String label,
        boolean embedded
) {
    public SubtitleTrackDto {
        Objects.requireNonNull(languageCode, "languageCode must not be null");
        Objects.requireNonNull(label, "label must not be null");
    }
}
