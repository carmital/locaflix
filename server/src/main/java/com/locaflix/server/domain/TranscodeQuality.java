package com.locaflix.server.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public enum TranscodeQuality {
    ORIGINAL("original", 0, 0, 0, 192_000, "avc1.640028,mp4a.40.2"),
    P1080("1080p", 1920, 1080, 5_000_000, 192_000, "avc1.640028,mp4a.40.2"),
    P720("720p", 1280, 720, 2_800_000, 128_000, "avc1.64001f,mp4a.40.2"),
    P480("480p", 854, 480, 1_200_000, 128_000, "avc1.64001e,mp4a.40.2");

    private final String profileName;
    private final int width;
    private final int height;
    private final int videoBitrateBps;
    private final int audioBitrateBps;
    private final String codecsAttribute;

    TranscodeQuality(
            final String profileName,
            final int width,
            final int height,
            final int videoBitrateBps,
            final int audioBitrateBps,
            final String codecsAttribute) {
        this.profileName = profileName;
        this.width = width;
        this.height = height;
        this.videoBitrateBps = videoBitrateBps;
        this.audioBitrateBps = audioBitrateBps;
        this.codecsAttribute = codecsAttribute;
    }

    public String profileName() {
        return profileName;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int videoBitrateBps() {
        return videoBitrateBps;
    }

    public int audioBitrateBps() {
        return audioBitrateBps;
    }

    public int totalBandwidthBps() {
        return videoBitrateBps + audioBitrateBps;
    }

    public String codecsAttribute() {
        return codecsAttribute;
    }

    public static TranscodeQuality fromPathSegment(final String rawQuality) {
        if (rawQuality == null || rawQuality.isBlank()) {
            throw new IllegalArgumentException("Quality profile must not be blank");
        }
        return switch (rawQuality.trim().toLowerCase(Locale.ROOT)) {
            case "original" -> ORIGINAL;
            case "1080p" -> P1080;
            case "720p" -> P720;
            case "480p" -> P480;
            default -> throw new IllegalArgumentException("Unsupported HLS quality profile: " + rawQuality);
        };
    }

    public static List<TranscodeQuality> transcodeLadderForSourceHeight(final int sourceHeight) {
        final List<TranscodeQuality> ladder = new ArrayList<>();
        if (sourceHeight <= 0 || sourceHeight >= P1080.height) {
            ladder.add(P1080);
        }
        if (sourceHeight <= 0 || sourceHeight >= P720.height) {
            ladder.add(P720);
        }
        ladder.add(P480);
        return List.copyOf(ladder);
    }
}
