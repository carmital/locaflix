package com.locaflix.server.domain;

import java.util.Locale;

public enum ArtworkType {
    POSTER("poster", 600, 900),
    BACKDROP("backdrop", 1280, 720);

    private final String slug;
    private final int targetWidth;
    private final int targetHeight;

    ArtworkType(final String slug, final int targetWidth, final int targetHeight) {
        this.slug = slug;
        this.targetWidth = targetWidth;
        this.targetHeight = targetHeight;
    }

    public String slug() {
        return slug;
    }

    public int targetWidth() {
        return targetWidth;
    }

    public int targetHeight() {
        return targetHeight;
    }

    public static ArtworkType fromPathSegment(final String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new IllegalArgumentException("Artwork type must not be blank");
        }
        return switch (rawType.trim().toLowerCase(Locale.ROOT)) {
            case "poster" -> POSTER;
            case "backdrop", "fanart" -> BACKDROP;
            default -> throw new IllegalArgumentException("Unsupported artwork type: " + rawType);
        };
    }
}
