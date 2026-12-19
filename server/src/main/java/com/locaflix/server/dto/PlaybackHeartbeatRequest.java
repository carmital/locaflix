package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

@RecordBuilder
public record PlaybackHeartbeatRequest(
        @NotNull Long mediaId,
        @PositiveOrZero double positionSeconds,
        @Positive double durationSeconds
) {}
