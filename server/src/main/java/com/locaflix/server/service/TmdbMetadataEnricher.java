package com.locaflix.server.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.EnrichedMetadata;
import com.locaflix.server.dto.EnrichedMetadataBuilder;
import com.locaflix.server.dto.ParsedMediaFilename;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
@RequiredArgsConstructor
public class TmdbMetadataEnricher implements MetadataEnricher {

    private static final String TMDB_IMAGE_BASE_URL = "https://image.tmdb.org/t/p/original";

    private final LocaflixMediaProperties mediaProperties;

    @Override
    public boolean isEnabled() {
        return mediaProperties.isTmdbEnabled();
    }

    @Override
    public Optional<EnrichedMetadata> enrich(final ParsedMediaFilename parsedFilename) {
        if (!isEnabled()) {
            return Optional.empty();
        }
        final String query = parsedFilename.mediaType() == MediaType.EPISODE
                && parsedFilename.seriesTitle() != null
                ? parsedFilename.seriesTitle()
                : parsedFilename.title();
        final String endpoint = parsedFilename.mediaType() == MediaType.EPISODE
                ? "/search/tv"
                : "/search/movie";

        try {
            final RestClient restClient = RestClient.builder()
                    .baseUrl(mediaProperties.tmdbBaseUrl())
                    .build();
            final TmdbSearchResponse response = restClient.get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path(endpoint)
                                .queryParam("api_key", mediaProperties.tmdbApiKey())
                                .queryParam("query", query);
                        if (parsedFilename.releaseYear() != null && parsedFilename.mediaType() == MediaType.MOVIE) {
                            builder = builder.queryParam("year", parsedFilename.releaseYear());
                        }
                        return builder.build();
                    })
                    .retrieve()
                    .body(TmdbSearchResponse.class);

            if (response == null || response.results() == null || response.results().isEmpty()) {
                return Optional.empty();
            }

            final TmdbResult top = response.results().getFirst();
            final String resolvedTitle = top.title() != null ? top.title() : top.name();
            final String releaseDate = top.releaseDate() != null ? top.releaseDate() : top.firstAirDate();
            final Integer releaseYear = extractYear(releaseDate);

            return Optional.of(EnrichedMetadataBuilder.builder()
                    .title(resolvedTitle)
                    .overview(top.overview())
                    .releaseYear(releaseYear)
                    .ageRating(null)
                    .genres(List.of())
                    .posterUrl(toFullImageUrl(top.posterPath()))
                    .backdropUrl(toFullImageUrl(top.backdropPath()))
                    .build());
        } catch (final RuntimeException ex) {
            log.warn("TMDB enrichment failed for query='{}': {}", query, ex.getMessage());
            return Optional.empty();
        }
    }

    private static String toFullImageUrl(final String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return TMDB_IMAGE_BASE_URL + path;
    }

    private static Integer extractYear(final String date) {
        if (date == null || date.length() < 4) {
            return null;
        }
        try {
            return Integer.parseInt(date.substring(0, 4));
        } catch (final NumberFormatException _) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TmdbSearchResponse(List<TmdbResult> results) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TmdbResult(
            String title,
            String name,
            String overview,
            @JsonProperty("release_date") String releaseDate,
            @JsonProperty("first_air_date") String firstAirDate,
            @JsonProperty("poster_path") String posterPath,
            @JsonProperty("backdrop_path") String backdropPath
    ) {}
}
