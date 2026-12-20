package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;

@RecordBuilder
public record AdminSystemInfoDto(
        String serverName,
        String serverVersion,
        String javaVersion,
        String osName,
        String osArch,
        boolean virtualThreadsActive,
        String activeEncoder,
        int activeTranscodeSessions,
        long totalMediaItems,
        long totalUsers,
        String scratchDir,
        long scratchBytesUsed,
        long artworkCacheBytesUsed,
        long storyboardCacheBytesUsed,
        Instant serverTime
) {
}
