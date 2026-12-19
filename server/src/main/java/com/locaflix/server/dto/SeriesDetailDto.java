package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record SeriesDetailDto(
        Long id,
        String title,
        String overview,
        Integer releaseYear,
        String ageRating,
        String posterUrl,
        String backdropUrl,
        List<SeasonDetailDto> seasons
) {
    public SeriesDetailDto {
        Objects.requireNonNull(title, "title must not be null");
        seasons = seasons == null ? List.of() : List.copyOf(seasons);
    }
}
