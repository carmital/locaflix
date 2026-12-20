package com.locaflix.server.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class StoryboardVttGenerator {

    public static final int INTERVAL_SECONDS = 10;
    public static final int TILE_WIDTH = 160;
    public static final int TILE_HEIGHT = 90;
    public static final int GRID_COLUMNS = 5;

    public record StoryboardGrid(
            int frameCount,
            int columns,
            int rows,
            int tileWidth,
            int tileHeight,
            int intervalSeconds
    ) {}

    public StoryboardGrid calculateGrid(final double durationSeconds) {
        final double effectiveDuration = durationSeconds > 0.0 ? durationSeconds : INTERVAL_SECONDS;
        final int frameCount = Math.max(1, (int) Math.ceil(effectiveDuration / INTERVAL_SECONDS));
        final int columns = Math.min(GRID_COLUMNS, frameCount);
        final int rows = (int) Math.ceil((double) frameCount / GRID_COLUMNS);
        return new StoryboardGrid(frameCount, columns, rows, TILE_WIDTH, TILE_HEIGHT, INTERVAL_SECONDS);
    }

    public String generateVtt(final double durationSeconds, final String streamToken) {
        final double effectiveDuration = durationSeconds > 0.0 ? durationSeconds : INTERVAL_SECONDS;
        final StoryboardGrid grid = calculateGrid(effectiveDuration);
        final String imageBaseUrl = buildSpriteImageUri(streamToken);

        final StringBuilder vtt = new StringBuilder(grid.frameCount() * 80 + 32);
        vtt.append("WEBVTT\n\n");

        for (int index = 0; index < grid.frameCount(); index++) {
            final double startSec = index * (double) INTERVAL_SECONDS;
            final double endSec = Math.min((index + 1) * (double) INTERVAL_SECONDS, effectiveDuration);
            final double safeEndSec = Math.max(startSec + 0.1, endSec);

            final int col = index % GRID_COLUMNS;
            final int row = index / GRID_COLUMNS;
            final int x = col * TILE_WIDTH;
            final int y = row * TILE_HEIGHT;

            vtt.append(formatVttTimestamp(startSec))
                    .append(" --> ")
                    .append(formatVttTimestamp(safeEndSec))
                    .append('\n')
                    .append(imageBaseUrl)
                    .append("#xywh=")
                    .append(x).append(',')
                    .append(y).append(',')
                    .append(TILE_WIDTH).append(',')
                    .append(TILE_HEIGHT)
                    .append("\n\n");
        }

        return vtt.toString();
    }

    public static String formatVttTimestamp(final double totalSeconds) {
        final long totalMillis = Math.max(0L, Math.round(totalSeconds * 1000.0));
        final long hours = totalMillis / 3_600_000L;
        final long minutes = (totalMillis % 3_600_000L) / 60_000L;
        final long seconds = (totalMillis % 60_000L) / 1000L;
        final long millis = totalMillis % 1000L;
        return String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis);
    }

    private static String buildSpriteImageUri(final String streamToken) {
        if (streamToken == null || streamToken.isBlank()) {
            return "storyboard.jpg";
        }
        return "storyboard.jpg?streamToken=" + URLEncoder.encode(streamToken, StandardCharsets.UTF_8);
    }
}
