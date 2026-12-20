package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.mapper.CatalogMapper;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.SeriesRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.CatalogService;
import com.locaflix.server.service.ContentAccessPolicy;
import com.locaflix.server.service.StreamingDecision;
import com.locaflix.server.service.StreamingDecisionService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private MediaItemRepository mediaItemRepository;
    @Mock
    private SeriesRepository seriesRepository;
    @Mock
    private PlaybackProgressRepository playbackProgressRepository;
    @Mock
    private StreamingDecisionService streamingDecisionService;
    @Mock
    private UserRepository userRepository;

    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        final CatalogMapper mapper = Mappers.getMapper(CatalogMapper.class);
        final ContentAccessPolicy policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
        catalogService = new CatalogService(
                mediaItemRepository, seriesRepository, playbackProgressRepository, streamingDecisionService, mapper, policy);
    }

    @Test
    void shouldBuildFeaturedHeroAndGenreRowsWithPlatformStreamingDecisions_whenFetchingCatalogSections() {
        // Given
        final MediaItem movie = new MediaItem();
        movie.setId(10L);
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Dune");
        movie.setFilePath("/media/dune.mkv");
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.HDR10);
        movie.setAudioCodec("truehd");
        movie.setAudioChannels(8);
        movie.setWidth(3840);
        movie.setHeight(2160);
        movie.setResolutionBadge("4K Ultra HD");
        movie.setDurationSeconds(9300.0);
        movie.setGenreList(List.of("Sci-Fi", "Adventure"));
        movie.setFeaturedHero(true);
        movie.addSubtitleTrack(new SubtitleTrack(2, "en", "English", "subrip", true, null));

        final StreamingDecision remuxDecision = new StreamingDecision.DirectStreamRemux(
                "Remux MKV for Apple TV", "aac", "fmp4");
        when(mediaItemRepository.searchWithDetails(null, null)).thenReturn(List.of(movie));
        when(streamingDecisionService.evaluate(movie, ClientPlatform.APPLE_TV, true)).thenReturn(remuxDecision);
        when(streamingDecisionService.resolveStreamUrl(10L, remuxDecision))
                .thenReturn("/api/v1/media/10/hls/master.m3u8?mode=remux");

        // When
        final CatalogSectionsResponse response =
                catalogService.getCatalogSections(null, null, null, ClientPlatform.APPLE_TV, true);

        // Then
        assertThat(response.featuredHero()).isNotNull();
        assertThat(response.featuredHero().title()).isEqualTo("Dune");
        assertThat(response.featuredHero().streamingMode()).isEqualTo(StreamingMode.DIRECT_STREAM_REMUX);
        assertThat(response.featuredHero().streamUrl()).isEqualTo("/api/v1/media/10/hls/master.m3u8?mode=remux");
        assertThat(response.featuredHero().subtitles()).hasSize(1);
        assertThat(response.rows()).extracting("title")
                .containsExactly("Movies", "Sci-Fi", "Adventure");
    }

    @Test
    void shouldThrowResourceNotFoundException_whenMediaDetailIdIsMissing() {
        // Given
        when(mediaItemRepository.findDetailedById(eq(999L))).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> catalogService.getMediaDetail(999L, null, ClientPlatform.WEB, true))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldMapMediaDetailWithDirectPlayDecision_whenMediaExists() {
        // Given
        final MediaItem movie = new MediaItem();
        movie.setId(5L);
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Inception");
        movie.setFilePath("/media/inception.mp4");
        movie.setPosterUrl("/media/Inception/poster.jpg");
        movie.setBackdropUrl("https://image.tmdb.org/t/p/original/backdrop.jpg");
        final StreamingDecision directPlay = new StreamingDecision.DirectPlay("video/mp4", 4_194_304L);

        when(mediaItemRepository.findDetailedById(5L)).thenReturn(Optional.of(movie));
        when(streamingDecisionService.evaluate(any(), eq(ClientPlatform.WEB), eq(true))).thenReturn(directPlay);
        when(streamingDecisionService.resolveStreamUrl(5L, directPlay)).thenReturn("/api/v1/media/5/stream");

        // When
        final MediaItemDto dto = catalogService.getMediaDetail(5L, null, ClientPlatform.WEB, true);

        // Then
        assertThat(dto.id()).isEqualTo(5L);
        assertThat(dto.streamingMode()).isEqualTo(StreamingMode.DIRECT_PLAY);
        assertThat(dto.streamUrl()).isEqualTo("/api/v1/media/5/stream");
        assertThat(dto.posterUrl()).isEqualTo("/api/v1/media/5/artwork/poster");
        assertThat(dto.backdropUrl()).isEqualTo("https://image.tmdb.org/t/p/original/backdrop.jpg");
    }

    @Test
    void shouldPreferFeatureMovieWithOverviewOverEpisode_whenNoFeaturedHeroFlagIsSet() {
        // Given: an episode appears first, followed by a 1080p movie with overview
        final MediaItem episode = new MediaItem();
        episode.setId(21L);
        episode.setMediaType(MediaType.EPISODE);
        episode.setTitle("Half Loop");
        episode.setFilePath("/media/s01e02.mkv");
        episode.setHeight(2160);

        final MediaItem movie = new MediaItem();
        movie.setId(22L);
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Big Buck Bunny");
        movie.setOverview("A giant rabbit takes on three rodents.");
        movie.setFilePath("/media/bbb.mp4");
        movie.setHeight(1080);

        final StreamingDecision directPlay = new StreamingDecision.DirectPlay("video/mp4", 4_194_304L);
        when(mediaItemRepository.searchWithDetails(null, null)).thenReturn(List.of(episode, movie));
        when(streamingDecisionService.evaluate(any(), eq(ClientPlatform.WEB), eq(true))).thenReturn(directPlay);
        when(streamingDecisionService.resolveStreamUrl(any(), eq(directPlay))).thenReturn("/api/v1/media/22/stream");

        // When
        final CatalogSectionsResponse sections =
                catalogService.getCatalogSections(null, null, null, ClientPlatform.WEB, true);

        // Then
        assertThat(sections.featuredHero()).isNotNull();
        assertThat(sections.featuredHero().title()).isEqualTo("Big Buck Bunny");
    }
}
