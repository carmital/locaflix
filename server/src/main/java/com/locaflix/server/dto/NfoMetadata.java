package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;

@RecordBuilder
public record NfoMetadata(
        String title,
        String overview,
        Integer releaseYear,
        String ageRating,
        List<String> genres,
        Integer seasonNumber,
        Integer episodeNumber
) {
    public NfoMetadata {
        genres = genres == null ? List.of() : List.copyOf(genres);
    }
}
