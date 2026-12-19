package com.locaflix.server.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "locaflix.media")
public record LocaflixMediaProperties(
        List<String> libraryPaths,
        @NotBlank String scratchDir,
        @Min(65536) long directPlayChunkBytes,
        boolean watchEnabled,
        @Min(1) int scanBatchSize,
        String tmdbApiKey,
        String tmdbBaseUrl
) {
    public static final long DEFAULT_DIRECT_PLAY_CHUNK_BYTES = 4L * 1024 * 1024;
    public static final int DEFAULT_SCAN_BATCH_SIZE = 50;
    public static final String DEFAULT_TMDB_BASE_URL = "https://api.themoviedb.org/3";

    public LocaflixMediaProperties {
        libraryPaths = libraryPaths == null ? List.of() : List.copyOf(libraryPaths);
        scratchDir = (scratchDir == null || scratchDir.isBlank()) ? "./data/scratch" : scratchDir;
        directPlayChunkBytes = directPlayChunkBytes <= 0 ? DEFAULT_DIRECT_PLAY_CHUNK_BYTES : directPlayChunkBytes;
        scanBatchSize = scanBatchSize <= 0 ? DEFAULT_SCAN_BATCH_SIZE : scanBatchSize;
        tmdbApiKey = tmdbApiKey == null ? "" : tmdbApiKey.trim();
        tmdbBaseUrl = (tmdbBaseUrl == null || tmdbBaseUrl.isBlank()) ? DEFAULT_TMDB_BASE_URL : tmdbBaseUrl.trim();
    }

    public boolean isTmdbEnabled() {
        return !tmdbApiKey.isBlank();
    }
}
