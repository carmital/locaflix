package com.locaflix.server.dto;

import java.time.Instant;

public record AdminCacheClearResponse(
        int deletedFiles,
        long reclaimedBytes,
        Instant clearedAt
) {
}
