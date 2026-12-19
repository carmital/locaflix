package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record CatalogRowDto(
        String id,
        String title,
        List<MediaItemDto> items
) {
    public CatalogRowDto {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(title, "title must not be null");
        items = items == null ? List.of() : List.copyOf(items);
    }
}
