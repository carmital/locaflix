package com.locaflix.server.domain;

import java.util.Locale;

public enum TranscodeMode {
    REMUX("remux"),
    TRANSCODE("transcode");

    private final String queryValue;

    TranscodeMode(final String queryValue) {
        this.queryValue = queryValue;
    }

    public String queryValue() {
        return queryValue;
    }

    public static TranscodeMode fromQueryParam(final String rawMode) {
        if (rawMode == null || rawMode.isBlank()) {
            return TRANSCODE;
        }
        return switch (rawMode.trim().toLowerCase(Locale.ROOT)) {
            case "remux", "direct_stream_remux" -> REMUX;
            case "transcode", "hls_transcode" -> TRANSCODE;
            default -> throw new IllegalArgumentException("Unsupported HLS mode: " + rawMode);
        };
    }
}
