package com.locaflix.server.service;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.dto.PlaybackProgressDtoBuilder;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlaybackService {

    public static final double COMPLETION_THRESHOLD_RATIO = 0.92;
    public static final double RESTART_THRESHOLD_RATIO = 0.02;

    private final PlaybackProgressRepository playbackProgressRepository;
    private final MediaItemRepository mediaItemRepository;
    private final UserRepository userRepository;
    private final CatalogService catalogService;
    private final ContentAccessPolicy contentAccessPolicy;
    private final Clock clock;

    @Transactional
    public PlaybackProgressDto recordHeartbeat(
            final Long userId,
            final PlaybackHeartbeatRequest request,
            final ClientPlatform platform) {
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }
        if (!Double.isFinite(request.positionSeconds()) || !Double.isFinite(request.durationSeconds())
                || request.durationSeconds() <= 0.0) {
            throw new IllegalArgumentException("positionSeconds and durationSeconds must be finite positive numbers");
        }

        final User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        final MediaItem mediaItem = mediaItemRepository.findDetailedById(request.mediaId())
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + request.mediaId()));
        contentAccessPolicy.assertCanAccess(user, mediaItem);
        if (mediaItem.getDurationSeconds() <= 0.0) {
            mediaItem.setDurationSeconds(request.durationSeconds());
            mediaItemRepository.save(mediaItem);
        }

        final double clampedPosition = Math.max(0.0, Math.min(request.positionSeconds(), request.durationSeconds()));
        final double ratio = clampedPosition / request.durationSeconds();

        final boolean completed;
        final double normalizedPosition;
        if (ratio >= COMPLETION_THRESHOLD_RATIO) {
            completed = true;
            normalizedPosition = clampedPosition;
        } else if (ratio < RESTART_THRESHOLD_RATIO) {
            completed = false;
            normalizedPosition = 0.0;
        } else {
            completed = false;
            normalizedPosition = clampedPosition;
        }

        final Instant now = Instant.now(clock);
        final PlaybackProgress progress = playbackProgressRepository
                .findByUserIdAndMediaItemId(userId, mediaItem.getId())
                .orElseGet(() -> new PlaybackProgress(
                        user, mediaItem, normalizedPosition, request.durationSeconds(), completed, platform));

        progress.setPositionSeconds(normalizedPosition);
        progress.setDurationSeconds(request.durationSeconds());
        progress.setCompleted(completed);
        progress.setLastClientPlatform(platform);
        progress.setUpdatedAt(now);
        playbackProgressRepository.save(progress);

        Long nextEpisodeMediaId = null;
        if (completed && mediaItem.getMediaType() == MediaType.EPISODE) {
            nextEpisodeMediaId = promoteNextEpisodeToContinueWatching(user, mediaItem, platform, now).orElse(null);
        }

        final double progressPercent = Math.min(100.0, Math.round(ratio * 10_000.0) / 100.0);
        log.debug("Recorded playback heartbeat userId={} mediaId={} platform={} percent={}% completed={}",
                userId, mediaItem.getId(), platform, progressPercent, completed);

        return PlaybackProgressDtoBuilder.builder()
                .mediaId(mediaItem.getId())
                .positionSeconds(normalizedPosition)
                .durationSeconds(request.durationSeconds())
                .progressPercent(progressPercent)
                .completed(completed)
                .lastClientPlatform(platform)
                .updatedAt(now)
                .nextEpisodeMediaId(nextEpisodeMediaId)
                .build();
    }

    @Transactional(readOnly = true)
    public List<MediaItemDto> getContinueWatching(
            final Long userId,
            final ClientPlatform platform,
            final boolean isLan) {
        if (userId == null) {
            return List.of();
        }
        return playbackProgressRepository.findContinueWatchingByUserId(userId).stream()
                .map(progress -> catalogService.toDto(progress.getMediaItem(), progress, platform, isLan))
                .toList();
    }

    private Optional<Long> promoteNextEpisodeToContinueWatching(
            final User user,
            final MediaItem finishedEpisode,
            final ClientPlatform platform,
            final Instant now) {
        if (finishedEpisode.getSeason() == null
                || finishedEpisode.getSeason().getSeries() == null
                || finishedEpisode.getEpisodeNumber() == null) {
            return Optional.empty();
        }
        final Long seriesId = finishedEpisode.getSeason().getSeries().getId();
        final int seasonNumber = finishedEpisode.getSeason().getSeasonNumber();
        final int episodeNumber = finishedEpisode.getEpisodeNumber();

        final List<MediaItem> following = mediaItemRepository.findFollowingEpisodes(seriesId, seasonNumber, episodeNumber);
        if (following.isEmpty()) {
            return Optional.empty();
        }

        final MediaItem nextEpisode = following.getFirst();
        final Optional<PlaybackProgress> existingNext =
                playbackProgressRepository.findByUserIdAndMediaItemId(user.getId(), nextEpisode.getId());
        if (existingNext.isEmpty()) {
            final PlaybackProgress queuedNext = new PlaybackProgress(
                    user,
                    nextEpisode,
                    0.0,
                    nextEpisode.getDurationSeconds(),
                    false,
                    platform);
            queuedNext.setUpdatedAt(now.plusMillis(1));
            playbackProgressRepository.save(queuedNext);
            log.debug("Promoted next episode mediaId={} for userId={}", nextEpisode.getId(), user.getId());
        }
        return Optional.of(nextEpisode.getId());
    }
}
