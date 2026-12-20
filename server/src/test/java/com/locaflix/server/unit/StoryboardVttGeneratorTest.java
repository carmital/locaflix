package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.service.StoryboardVttGenerator;
import org.junit.jupiter.api.Test;

class StoryboardVttGeneratorTest {

    private final StoryboardVttGenerator generator = new StoryboardVttGenerator();

    @Test
    void shouldCalculateGridRowsAndColumnsAndEmitXywhSpriteCoordinates_whenGeneratingStoryboardVtt() {
        // Given: 75 seconds -> 8 frames (10s interval) -> 5 columns x 2 rows
        final double durationSeconds = 75.0;

        // When
        final StoryboardVttGenerator.StoryboardGrid grid = generator.calculateGrid(durationSeconds);
        final String vtt = generator.generateVtt(durationSeconds, "tok.xyz");

        // Then
        assertThat(grid.frameCount()).isEqualTo(8);
        assertThat(grid.columns()).isEqualTo(5);
        assertThat(grid.rows()).isEqualTo(2);

        assertThat(vtt).startsWith("WEBVTT\n\n");
        // Frame 0: row 0, col 0 -> (0, 0)
        assertThat(vtt).contains("00:00:00.000 --> 00:00:10.000\nstoryboard.jpg?streamToken=tok.xyz#xywh=0,0,160,90");
        // Frame 4: row 0, col 4 -> (640, 0)
        assertThat(vtt).contains("00:00:40.000 --> 00:00:50.000\nstoryboard.jpg?streamToken=tok.xyz#xywh=640,0,160,90");
        // Frame 5: row 1, col 0 -> (0, 90)
        assertThat(vtt).contains("00:00:50.000 --> 00:01:00.000\nstoryboard.jpg?streamToken=tok.xyz#xywh=0,90,160,90");
        // Frame 7 (last): clamped to 00:01:15.000, row 1, col 2 -> (320, 90)
        assertThat(vtt).contains("00:01:10.000 --> 00:01:15.000\nstoryboard.jpg?streamToken=tok.xyz#xywh=320,90,160,90");
    }

    @Test
    void shouldFormatMultiHourTimestampsAccurately_whenFormattingSeconds() {
        // When / Then
        assertThat(StoryboardVttGenerator.formatVttTimestamp(0.0)).isEqualTo("00:00:00.000");
        assertThat(StoryboardVttGenerator.formatVttTimestamp(3661.25)).isEqualTo("01:01:01.250");
        assertThat(StoryboardVttGenerator.formatVttTimestamp(7384.5)).isEqualTo("02:03:04.500");
    }

    @Test
    void shouldOmitStreamTokenQueryAndEmitSingleCue_whenDurationIsZeroAndTokenMissing() {
        // When
        final String vtt = generator.generateVtt(0.0, null);

        // Then
        assertThat(vtt).contains("00:00:00.000 --> 00:00:10.000\nstoryboard.jpg#xywh=0,0,160,90");
        assertThat(vtt).doesNotContain("streamToken=");
    }
}
