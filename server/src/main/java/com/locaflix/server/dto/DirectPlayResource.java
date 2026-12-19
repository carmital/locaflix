package com.locaflix.server.dto;

import java.util.Objects;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.MediaType;

public record DirectPlayResource(
        ResourceRegion region,
        MediaType contentType,
        long totalLength
) {
    public DirectPlayResource {
        Objects.requireNonNull(region, "region must not be null");
        Objects.requireNonNull(contentType, "contentType must not be null");
        if (totalLength < 0) {
            throw new IllegalArgumentException("totalLength must not be negative");
        }
    }
}
