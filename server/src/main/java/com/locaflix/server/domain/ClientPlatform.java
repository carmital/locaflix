package com.locaflix.server.domain;

import java.util.Locale;

public enum ClientPlatform {
    WEB,
    IOS,
    ANDROID,
    ANDROID_TV,
    APPLE_TV;

    public static ClientPlatform fromHeader(final String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return WEB;
        }
        return switch (headerValue.trim().toUpperCase(Locale.ROOT)) {
            case "IOS" -> IOS;
            case "ANDROID" -> ANDROID;
            case "ANDROID_TV" -> ANDROID_TV;
            case "APPLE_TV", "TVOS" -> APPLE_TV;
            default -> WEB;
        };
    }

    public boolean isTvPlatform() {
        return this == ANDROID_TV || this == APPLE_TV;
    }

    public boolean isApplePlatform() {
        return this == IOS || this == APPLE_TV;
    }
}
