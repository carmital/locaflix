package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record SeasonDetailDto(
        Long id,
        int seasonNumber,
        String title,
        List<MediaItemDto> episodes
) {
    public SeasonDetailDto {
        Objects.requireNonNull(title, "title must not be null");
        episodes = episodes == null ? List.of() : List.copyOf(episodes);
    }
}
