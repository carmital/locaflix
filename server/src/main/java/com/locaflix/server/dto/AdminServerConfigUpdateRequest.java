package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@RecordBuilder
public record AdminServerConfigUpdateRequest(
        @NotBlank String serverName,
        @NotNull List<String> libraryPaths,
        @NotBlank String scratchDir,
        @Min(65536) @Max(33554432) long directPlayChunkBytes,
        boolean watchEnabled,
        @Min(1) @Max(500) int scanBatchSize,
        @NotBlank String tmdbBaseUrl,
        @NotBlank String ffmpegBinary,
        @NotBlank String hardwareAccelerationMode,
        @DecimalMin("1.0") @DecimalMax("15.0") double segmentDurationSeconds,
        @Min(10) @Max(3600) long idleTimeoutSeconds,
        @Min(500) @Max(120000) long segmentWaitTimeoutMs,
        @Min(1) @Max(30) int seekAheadThresholdSegments,
        boolean mdnsEnabled,
        @NotBlank String mdnsServiceName,
        @NotBlank String localServerUrl,
        String remoteServerUrl,
        @NotNull List<String> allowedOrigins,
        @Min(60) long jwtExpirationSeconds,
        @Min(300) long refreshExpirationSeconds,
        @Min(60) long streamTokenExpirationSeconds,
        @Min(1) @Max(1000) int loginRateLimitMaxAttempts,
        @Min(1) @Max(3600) long loginRateLimitWindowSeconds
) {
    public AdminServerConfigUpdateRequest {
        libraryPaths = libraryPaths == null ? List.of() : List.copyOf(libraryPaths);
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        remoteServerUrl = remoteServerUrl == null ? "" : remoteServerUrl.trim();
    }
}
