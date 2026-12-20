package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.LibraryScanResponse;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.SeriesDetailDto;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CatalogIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("catalog-integration.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldAdaptStreamingDecisionPerClientPlatformAcrossCatalogAndSeriesEndpoints_whenQueryingLiveApi() {
        // Given
        final MediaItem hevcMkvMovie = new MediaItem();
        hevcMkvMovie.setMediaType(MediaType.MOVIE);
        hevcMkvMovie.setTitle("Interstellar");
        hevcMkvMovie.setFilePath("/media/interstellar.mkv");
        hevcMkvMovie.setFileSizeBytes(20_000_000_000L);
        hevcMkvMovie.setContainerFormat("mkv");
        hevcMkvMovie.setVideoCodec("hevc");
        hevcMkvMovie.setHdrFormat(HdrFormat.HDR10);
        hevcMkvMovie.setAudioCodec("truehd");
        hevcMkvMovie.setAudioChannels(8);
        hevcMkvMovie.setWidth(3840);
        hevcMkvMovie.setHeight(2160);
        hevcMkvMovie.setResolutionBadge("4K Ultra HD");
        hevcMkvMovie.setDurationSeconds(10140.0);
        hevcMkvMovie.setGenreList(List.of("Sci-Fi", "Drama"));
        hevcMkvMovie.setFeaturedHero(true);
        final MediaItem savedMovie = mediaItemRepository.saveAndFlush(hevcMkvMovie);

        final Series series = seriesRepository.save(new Series("Andor"));
        final Season season1 = seasonRepository.save(new Season(series, 1, "Season 1"));
        final MediaItem episode = new MediaItem();
        episode.setMediaType(MediaType.EPISODE);
        episode.setTitle("Kassa");
        episode.setFilePath("/media/andor-s01e01.mp4");
        episode.setFileSizeBytes(3_000_000_000L);
        episode.setContainerFormat("mp4");
        episode.setVideoCodec("h264");
        episode.setAudioCodec("aac");
        episode.setDurationSeconds(2500.0);
        episode.setSeason(season1);
        episode.setEpisodeNumber(1);
        mediaItemRepository.saveAndFlush(episode);

        final User admin = userRepository.findByUsername("admin").orElseThrow();
        final String bearerToken = "Bearer " + jwtTokenProvider.generateAccessToken(admin);
        final RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader(HttpHeaders.AUTHORIZATION, bearerToken)
                .build();

        // When
        final MediaItemDto androidTvDto = client.get()
                .uri("/api/v1/media/{id}", savedMovie.getId())
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "ANDROID_TV")
                .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN")
                .retrieve()
                .body(MediaItemDto.class);

        final MediaItemDto appleTvDto = client.get()
                .uri("/api/v1/media/{id}", savedMovie.getId())
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "APPLE_TV")
                .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN")
                .retrieve()
                .body(MediaItemDto.class);

        final MediaItemDto webWanDto = client.get()
                .uri("/api/v1/media/{id}", savedMovie.getId())
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "WEB")
                .header(LocaflixHeaders.HEADER_NETWORK_MODE, "WAN")
                .retrieve()
                .body(MediaItemDto.class);

        final CatalogSectionsResponse sections = client.get()
                .uri("/api/v1/library/sections")
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "ANDROID_TV")
                .retrieve()
                .body(CatalogSectionsResponse.class);

        final SeriesDetailDto seriesDetail = client.get()
                .uri("/api/v1/series/{id}", series.getId())
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "WEB")
                .retrieve()
                .body(SeriesDetailDto.class);

        final ResponseEntity<LibraryScanResponse> scanResponse = client.post()
                .uri("/api/v1/library/scan")
                .retrieve()
                .toEntity(LibraryScanResponse.class);

        // Then
        assertThat(androidTvDto).isNotNull();
        assertThat(androidTvDto.streamingMode()).isEqualTo(StreamingMode.DIRECT_PLAY);
        assertThat(appleTvDto).isNotNull();
        assertThat(appleTvDto.streamingMode()).isEqualTo(StreamingMode.DIRECT_STREAM_REMUX);
        assertThat(webWanDto).isNotNull();
        assertThat(webWanDto.streamingMode()).isEqualTo(StreamingMode.HLS_TRANSCODE);

        assertThat(sections).isNotNull();
        assertThat(sections.featuredHero()).isNotNull();
        assertThat(sections.featuredHero().title()).isEqualTo("Interstellar");
        assertThat(sections.rows()).extracting("title").contains("Movies", "TV Shows & Episodes", "Sci-Fi");

        assertThat(seriesDetail).isNotNull();
        assertThat(seriesDetail.title()).isEqualTo("Andor");
        assertThat(seriesDetail.seasons()).hasSize(1);
        assertThat(seriesDetail.seasons().getFirst().episodes()).hasSize(1);
        assertThat(seriesDetail.seasons().getFirst().episodes().getFirst().streamingMode())
                .isEqualTo(StreamingMode.DIRECT_PLAY);

        assertThat(scanResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(scanResponse.getBody()).isNotNull();
        assertThat(scanResponse.getBody().indexedCount()).isEqualTo(0);
    }
}
