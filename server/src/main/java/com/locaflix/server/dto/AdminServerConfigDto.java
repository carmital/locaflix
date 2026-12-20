package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record AdminServerConfigDto(
        String serverName,
        List<String> libraryPaths,
        String scratchDir,
        long directPlayChunkBytes,
        boolean watchEnabled,
        int scanBatchSize,
        boolean tmdbConfigured,
        String tmdbBaseUrl,
        String ffmpegBinary,
        String hardwareAccelerationMode,
        double segmentDurationSeconds,
        long idleTimeoutSeconds,
        long segmentWaitTimeoutMs,
        int seekAheadThresholdSegments,
        boolean mdnsEnabled,
        String mdnsServiceName,
        String localServerUrl,
        String remoteServerUrl,
        List<String> allowedOrigins,
        long jwtExpirationSeconds,
        long refreshExpirationSeconds,
        long streamTokenExpirationSeconds,
        int loginRateLimitMaxAttempts,
        long loginRateLimitWindowSeconds,
        String jwtSecretMasked,
        boolean hasPersistedOverrides,
        Instant lastUpdatedAt,
        String lastUpdatedBy
) {
    public AdminServerConfigDto {
        Objects.requireNonNull(serverName, "serverName must not be null");
        libraryPaths = libraryPaths == null ? List.of() : List.copyOf(libraryPaths);
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
