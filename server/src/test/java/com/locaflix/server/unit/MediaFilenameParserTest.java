package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.ParsedMediaFilename;
import com.locaflix.server.service.MediaFilenameParser;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MediaFilenameParserTest {

    private final MediaFilenameParser parser = new MediaFilenameParser();

    @Test
    void shouldParseMovieWithParenthesizedYearAndResolution_whenMovieFilenameGiven() {
        // Given
        final Path path = Path.of("Inception (2010) [2160p].mp4");

        // When
        final ParsedMediaFilename parsed = parser.parse(path);

        // Then
        assertThat(parsed.mediaType()).isEqualTo(MediaType.MOVIE);
        assertThat(parsed.title()).isEqualTo("Inception");
        assertThat(parsed.releaseYear()).isEqualTo(2010);
        assertThat(parsed.containerFormat()).isEqualTo("mp4");
        assertThat(parsed.resolutionHint()).isEqualTo("4K Ultra HD");
        assertThat(parsed.seriesTitle()).isNull();
    }

    @Test
    void shouldParseMovieWithDotSeparatedYearAndReleaseTags_whenSceneFilenameGiven() {
        // Given
        final Path path = Path.of("Blade.Runner.2049.2017.1080p.BluRay.x265.mkv");

        // When
        final ParsedMediaFilename parsed = parser.parse(path);

        // Then
        assertThat(parsed.mediaType()).isEqualTo(MediaType.MOVIE);
        assertThat(parsed.title()).isEqualTo("Blade Runner 2049");
        assertThat(parsed.releaseYear()).isEqualTo(2017);
        assertThat(parsed.containerFormat()).isEqualTo("mkv");
        assertThat(parsed.resolutionHint()).isEqualTo("1080p");
    }

    @Test
    void shouldParseEpisodeWithSxxExxPattern_whenTvEpisodeFilenameGiven() {
        // Given
        final Path path = Path.of("Severance.S01E04.The.You.You.Are.2160p.HDR10.mkv");

        // When
        final ParsedMediaFilename parsed = parser.parse(path);

        // Then
        assertThat(parsed.mediaType()).isEqualTo(MediaType.EPISODE);
        assertThat(parsed.seriesTitle()).isEqualTo("Severance");
        assertThat(parsed.seasonNumber()).isEqualTo(1);
        assertThat(parsed.episodeNumber()).isEqualTo(4);
        assertThat(parsed.title()).isEqualTo("The You You Are");
        assertThat(parsed.resolutionHint()).isEqualTo("4K Ultra HD");
    }

    @Test
    void shouldParseEpisodeWithAlternate1x06Pattern_whenTvEpisodeHasNoTags() {
        // Given
        final Path path = Path.of("Andor 1x06 The Eye.mp4");

        // When
        final ParsedMediaFilename parsed = parser.parse(path);

        // Then
        assertThat(parsed.mediaType()).isEqualTo(MediaType.EPISODE);
        assertThat(parsed.seriesTitle()).isEqualTo("Andor");
        assertThat(parsed.seasonNumber()).isEqualTo(1);
        assertThat(parsed.episodeNumber()).isEqualTo(6);
        assertThat(parsed.title()).isEqualTo("The Eye");
    }

    @Test
    void shouldExtractSubtitleLanguages_whenMatchingSidecarSubtitles() {
        // Given
        final String videoBase = "Inception (2010)";

        // When / Then
        assertThat(parser.extractSubtitleLanguage(videoBase, Path.of("Inception (2010).en.srt"))).contains("en");
        assertThat(parser.extractSubtitleLanguage(videoBase, Path.of("Inception (2010).es.forced.vtt"))).contains("es");
        assertThat(parser.extractSubtitleLanguage(videoBase, Path.of("Inception (2010).srt"))).contains("und");
        assertThat(parser.extractSubtitleLanguage(videoBase, Path.of("OtherMovie.en.srt"))).isEmpty();
    }
}
