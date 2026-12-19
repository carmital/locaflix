package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.ParsedMediaFilenameBuilder;
import com.locaflix.server.service.TmdbMetadataEnricher;
import java.util.List;
import org.junit.jupiter.api.Test;

class TmdbMetadataEnricherUnitTest {

    @Test
    void shouldBeDisabledAndReturnEmpty_whenTmdbApiKeyIsBlank() {
        // Given
        final LocaflixMediaProperties properties = new LocaflixMediaProperties(
                List.of(), "./scratch", 4_194_304L, false, 50, "", "https://api.themoviedb.org/3");
        final TmdbMetadataEnricher enricher = new TmdbMetadataEnricher(properties);
        final var parsed = ParsedMediaFilenameBuilder.builder()
                .mediaType(MediaType.MOVIE)
                .title("Inception")
                .releaseYear(2010)
                .containerFormat("mp4")
                .build();

        // When / Then
        assertThat(enricher.isEnabled()).isFalse();
        assertThat(enricher.enrich(parsed)).isEmpty();
    }

    @Test
    void shouldReportEnabled_whenTmdbApiKeyIsConfigured() {
        // Given
        final LocaflixMediaProperties properties = new LocaflixMediaProperties(
                List.of(), "./scratch", 4_194_304L, false, 50, "demo-tmdb-key", "https://api.themoviedb.org/3");
        final TmdbMetadataEnricher enricher = new TmdbMetadataEnricher(properties);

        // When / Then
        assertThat(enricher.isEnabled()).isTrue();
    }
}
