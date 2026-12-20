package com.locaflix.server.dto;

import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.Objects;

@RecordBuilder
public record DeviceCodeResponse(
        String deviceCode,
        String userCode,
        String qrPayload,
        long expiresInSeconds,
        int pollIntervalSeconds
) {
    public DeviceCodeResponse {
        Objects.requireNonNull(deviceCode, "deviceCode must not be null");
        Objects.requireNonNull(userCode, "userCode must not be null");
        Objects.requireNonNull(qrPayload, "qrPayload must not be null");
    }
}
