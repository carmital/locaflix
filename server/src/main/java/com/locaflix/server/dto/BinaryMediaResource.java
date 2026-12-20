package com.locaflix.server.dto;

import java.util.Objects;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

public record BinaryMediaResource(
        Resource resource,
        MediaType contentType,
        long contentLength
) {
    public BinaryMediaResource {
        Objects.requireNonNull(resource, "resource must not be null");
        Objects.requireNonNull(contentType, "contentType must not be null");
        if (contentLength < 0L) {
            throw new IllegalArgumentException("contentLength must not be negative");
        }
    }
}
