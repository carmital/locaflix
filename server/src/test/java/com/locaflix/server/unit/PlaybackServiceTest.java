package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.CatalogService;
import com.locaflix.server.service.ContentAccessPolicy;
import com.locaflix.server.service.PlaybackService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlaybackServiceTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-12-19T18:00:00Z");

    @Mock
    private PlaybackProgressRepository playbackProgressRepository;
    @Mock
    private MediaItemRepository mediaItemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CatalogService catalogService;

    private PlaybackService playbackService;

    @BeforeEach
    void setUp() {
        final ContentAccessPolicy policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
        playbackService = new PlaybackService(
                playbackProgressRepository,
                mediaItemRepository,
                userRepository,
                catalogService,
                policy,
                Clock.fixed(FIXED_TIME, ZoneOffset.UTC));
    }

    @Test
    void shouldMarkCompletedAndPromoteNextEpisode_whenEpisodeReaches92Percent() {
        // Given
        final User user = new User("tal", "hash", "Tal", User.ROLE_ADMIN);
        user.setId(1L);
        final Series series = new Series("Severance");
        series.setId(10L);
        final Season season1 = new Season(series, 1, "Season 1");
        season1.setId(100L);

        final MediaItem ep1 = new MediaItem();
        ep1.setId(1001L);
        ep1.setMediaType(MediaType.EPISODE);
        ep1.setTitle("Episode 1");
        ep1.setDurationSeconds(3000.0);
        ep1.setSeason(season1);
        ep1.setEpisodeNumber(1);

        final MediaItem ep2 = new MediaItem();
        ep2.setId(1002L);
        ep2.setMediaType(MediaType.EPISODE);
        ep2.setTitle("Episode 2");
        ep2.setDurationSeconds(3100.0);
        ep2.setSeason(season1);
        ep2.setEpisodeNumber(2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(mediaItemRepository.findDetailedById(1001L)).thenReturn(Optional.of(ep1));
        when(playbackProgressRepository.findByUserIdAndMediaItemId(1L, 1001L)).thenReturn(Optional.empty());
        when(mediaItemRepository.findFollowingEpisodes(10L, 1, 1)).thenReturn(List.of(ep2));
        when(playbackProgressRepository.findByUserIdAndMediaItemId(1L, 1002L)).thenReturn(Optional.empty());

        // When
        final PlaybackProgressDto dto = playbackService.recordHeartbeat(
                1L, new PlaybackHeartbeatRequest(1001L, 2790.0, 3000.0), ClientPlatform.APPLE_TV);

        // Then
        assertThat(dto.completed()).isTrue();
        assertThat(dto.progressPercent()).isEqualTo(93.0);
        assertThat(dto.lastClientPlatform()).isEqualTo(ClientPlatform.APPLE_TV);
        assertThat(dto.nextEpisodeMediaId()).isEqualTo(1002L);

        final ArgumentCaptor<PlaybackProgress> captor = ArgumentCaptor.forClass(PlaybackProgress.class);
        verify(playbackProgressRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(1).getMediaItem().getId()).isEqualTo(1002L);
        assertThat(captor.getAllValues().get(1).isCompleted()).isFalse();
        assertThat(captor.getAllValues().get(1).getPositionSeconds()).isEqualTo(0.0);
    }

    @Test
    void shouldResetProgressToZeroAndUncomplete_whenRestartedBelow2Percent() {
        // Given
        final User user = new User("tal", "hash", "Tal", User.ROLE_ADMIN);
        user.setId(1L);
        final MediaItem movie = new MediaItem();
        movie.setId(50L);
        movie.setMediaType(MediaType.MOVIE);
        movie.setDurationSeconds(7200.0);

        final PlaybackProgress existing = new PlaybackProgress(user, movie, 7000.0, 7200.0, true, ClientPlatform.WEB);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(mediaItemRepository.findDetailedById(50L)).thenReturn(Optional.of(movie));
        when(playbackProgressRepository.findByUserIdAndMediaItemId(1L, 50L)).thenReturn(Optional.of(existing));

        // When
        final PlaybackProgressDto dto = playbackService.recordHeartbeat(
                1L, new PlaybackHeartbeatRequest(50L, 60.0, 7200.0), ClientPlatform.IOS);

        // Then
        assertThat(dto.completed()).isFalse();
        assertThat(dto.positionSeconds()).isEqualTo(0.0);
        assertThat(dto.lastClientPlatform()).isEqualTo(ClientPlatform.IOS);
        verify(playbackProgressRepository).save(any(PlaybackProgress.class));
    }

    @Test
    void shouldThrowResourceNotFound_whenUserDoesNotExist() {
        // Given
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> playbackService.recordHeartbeat(
                999L, new PlaybackHeartbeatRequest(1L, 120.0, 3600.0), ClientPlatform.WEB))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
