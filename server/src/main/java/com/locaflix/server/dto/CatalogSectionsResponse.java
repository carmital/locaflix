package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;

@RecordBuilder
public record CatalogSectionsResponse(
        MediaItemDto featuredHero,
        List<MediaItemDto> continueWatching,
        List<CatalogRowDto> rows
) {
    public CatalogSectionsResponse {
        continueWatching = continueWatching == null ? List.of() : List.copyOf(continueWatching);
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
}
