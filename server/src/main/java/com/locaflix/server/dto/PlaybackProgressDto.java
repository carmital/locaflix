package com.locaflix.server.dto;

import com.locaflix.server.domain.ClientPlatform;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import java.util.Objects;

@RecordBuilder
public record PlaybackProgressDto(
        Long mediaId,
        double positionSeconds,
        double durationSeconds,
        double progressPercent,
        boolean completed,
        ClientPlatform lastClientPlatform,
        Instant updatedAt,
        Long nextEpisodeMediaId
) {
    public PlaybackProgressDto {
        Objects.requireNonNull(mediaId, "mediaId must not be null");
        Objects.requireNonNull(lastClientPlatform, "lastClientPlatform must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }
}
