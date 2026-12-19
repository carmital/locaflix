package com.locaflix.server.dto;

import com.locaflix.server.domain.MediaType;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record ParsedMediaFilename(
        MediaType mediaType,
        String title,
        String seriesTitle,
        Integer releaseYear,
        Integer seasonNumber,
        Integer episodeNumber,
        String containerFormat,
        String resolutionHint
) {
    public ParsedMediaFilename {
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(containerFormat, "containerFormat must not be null");
    }
}
