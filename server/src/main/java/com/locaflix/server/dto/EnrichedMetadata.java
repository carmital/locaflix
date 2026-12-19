package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;

@RecordBuilder
public record EnrichedMetadata(
        String title,
        String overview,
        Integer releaseYear,
        String ageRating,
        List<String> genres,
        String posterUrl,
        String backdropUrl
) {
    public EnrichedMetadata {
        genres = genres == null ? List.of() : List.copyOf(genres);
    }
}
