package com.locaflix.server.service;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.CatalogRowDto;
import com.locaflix.server.dto.CatalogRowDtoBuilder;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.CatalogSectionsResponseBuilder;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.SeasonDetailDto;
import com.locaflix.server.dto.SeriesDetailDto;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.mapper.CatalogMapper;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.SeriesRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogService {

    private final MediaItemRepository mediaItemRepository;
    private final SeriesRepository seriesRepository;
    private final PlaybackProgressRepository playbackProgressRepository;
    private final StreamingDecisionService streamingDecisionService;
    private final CatalogMapper catalogMapper;
    private final ContentAccessPolicy contentAccessPolicy;

    @Transactional(readOnly = true)
    public CatalogSectionsResponse getCatalogSections(
            final Long userId,
            final String search,
            final String genre,
            final ClientPlatform platform,
            final boolean isLan) {
        final String normalizedSearch = normalizeFilter(search);
        final String normalizedGenre = normalizeFilter(genre);
        final User requestingUser = contentAccessPolicy.findUser(userId).orElse(null);

        final List<MediaItem> matchingItems = mediaItemRepository.searchWithDetails(normalizedSearch, normalizedGenre)
                .stream()
                .filter(item -> contentAccessPolicy.canAccess(requestingUser, item))
                .toList();
        final Map<Long, PlaybackProgress> progressByMediaId = loadProgressMap(userId, matchingItems);

        final List<MediaItemDto> allDtos = matchingItems.stream()
                .map(item -> toDto(item, progressByMediaId.get(item.getId()), platform, isLan))
                .toList();

        final MediaItemDto featuredHero = resolveFeaturedHero(matchingItems, progressByMediaId, allDtos, platform, isLan);
        final List<MediaItemDto> continueWatching = resolveContinueWatching(userId, requestingUser, platform, isLan);
        final List<CatalogRowDto> rows = buildCatalogRows(allDtos);

        return CatalogSectionsResponseBuilder.builder()
                .featuredHero(featuredHero)
                .continueWatching(continueWatching)
                .rows(rows)
                .build();
    }

    @Transactional(readOnly = true)
    public MediaItemDto getMediaDetail(
            final Long mediaId,
            final Long userId,
            final ClientPlatform platform,
            final boolean isLan) {
        final MediaItem item = mediaItemRepository.findDetailedById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
        contentAccessPolicy.assertCanAccess(userId, item);
        final PlaybackProgress progress = userId != null
                ? playbackProgressRepository.findByUserIdAndMediaItemId(userId, mediaId).orElse(null)
                : null;
        return toDto(item, progress, platform, isLan);
    }

    @Transactional(readOnly = true)
    public SeriesDetailDto getSeriesDetail(
            final Long seriesId,
            final Long userId,
            final ClientPlatform platform,
            final boolean isLan) {
        final Series series = seriesRepository.findDetailedById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found: " + seriesId));
        final User requestingUser = contentAccessPolicy.findUser(userId).orElse(null);
        final List<MediaItem> allEpisodes = mediaItemRepository.findEpisodesBySeriesId(seriesId);
        final List<MediaItem> episodes = allEpisodes.stream()
                .filter(ep -> contentAccessPolicy.canAccess(requestingUser, ep))
                .toList();
        if (requestingUser != null && !requestingUser.isAdmin() && !allEpisodes.isEmpty() && episodes.isEmpty()) {
            throw new AccessDeniedException(
                    "Your account does not have permission to access this TV series.");
        }
        final Map<Long, PlaybackProgress> progressByMediaId = loadProgressMap(userId, episodes);

        final Map<Long, List<MediaItemDto>> episodesBySeasonId = episodes.stream()
                .filter(ep -> ep.getSeason() != null)
                .collect(Collectors.groupingBy(
                        ep -> ep.getSeason().getId(),
                        LinkedHashMap::new,
                        Collectors.mapping(
                                ep -> toDto(ep, progressByMediaId.get(ep.getId()), platform, isLan),
                                Collectors.toList())));

        final List<SeasonDetailDto> seasonDtos = series.getSeasons().stream()
                .map(season -> catalogMapper.toSeasonDetailDto(
                        season,
                        episodesBySeasonId.getOrDefault(season.getId(), List.of())))
                .toList();

        return catalogMapper.toSeriesDetailDto(series, seasonDtos);
    }

    public MediaItemDto toDto(
            final MediaItem item,
            final PlaybackProgress progress,
            final ClientPlatform platform,
            final boolean isLan) {
        final StreamingDecision decision = streamingDecisionService.evaluate(item, platform, isLan);
        final String streamUrl = streamingDecisionService.resolveStreamUrl(item.getId(), decision);
        final Double resumePosition = (progress != null && !progress.isCompleted())
                ? progress.getPositionSeconds()
                : null;
        final ClientPlatform lastPlatform = progress != null ? progress.getLastClientPlatform() : null;
        return catalogMapper.toMediaItemDto(item, decision.mode(), streamUrl, resumePosition, lastPlatform);
    }

    private MediaItemDto resolveFeaturedHero(
            final List<MediaItem> matchingItems,
            final Map<Long, PlaybackProgress> progressByMediaId,
            final List<MediaItemDto> allDtos,
            final ClientPlatform platform,
            final boolean isLan) {
        for (final MediaItem item : matchingItems) {
            if (item.isFeaturedHero()) {
                return toDto(item, progressByMediaId.get(item.getId()), platform, isLan);
            }
        }
        // Prefer a feature movie with an overview & highest resolution over an arbitrary episode
        MediaItem bestMovie = null;
        for (final MediaItem item : matchingItems) {
            if (item.getMediaType() != MediaType.MOVIE) {
                continue;
            }
            if (bestMovie == null || isBetterHeroCandidate(item, bestMovie)) {
                bestMovie = item;
            }
        }
        if (bestMovie != null) {
            return toDto(bestMovie, progressByMediaId.get(bestMovie.getId()), platform, isLan);
        }
        return allDtos.isEmpty() ? null : allDtos.getFirst();
    }

    private static boolean isBetterHeroCandidate(final MediaItem candidate, final MediaItem current) {
        final boolean candidateHasOverview = candidate.getOverview() != null && !candidate.getOverview().isBlank();
        final boolean currentHasOverview = current.getOverview() != null && !current.getOverview().isBlank();
        if (candidateHasOverview != currentHasOverview) {
            return candidateHasOverview;
        }
        return candidate.getHeight() > current.getHeight();
    }

    private List<MediaItemDto> resolveContinueWatching(
            final Long userId,
            final User requestingUser,
            final ClientPlatform platform,
            final boolean isLan) {
        if (userId == null) {
            return List.of();
        }
        return playbackProgressRepository.findContinueWatchingByUserId(userId).stream()
                .filter(progress -> contentAccessPolicy.canAccess(requestingUser, progress.getMediaItem()))
                .map(progress -> toDto(progress.getMediaItem(), progress, platform, isLan))
                .toList();
    }

    private List<CatalogRowDto> buildCatalogRows(final List<MediaItemDto> allDtos) {
        final List<CatalogRowDto> rows = new ArrayList<>();

        final List<MediaItemDto> movies = allDtos.stream()
                .filter(dto -> dto.mediaType() == MediaType.MOVIE)
                .toList();
        if (!movies.isEmpty()) {
            rows.add(CatalogRowDtoBuilder.builder().id("movies").title("Movies").items(movies).build());
        }

        final List<MediaItemDto> episodes = allDtos.stream()
                .filter(dto -> dto.mediaType() == MediaType.EPISODE)
                .toList();
        if (!episodes.isEmpty()) {
            rows.add(CatalogRowDtoBuilder.builder().id("series").title("TV Shows & Episodes").items(episodes).build());
        }

        final Map<String, List<MediaItemDto>> byGenre = new LinkedHashMap<>();
        for (final MediaItemDto dto : allDtos) {
            for (final String genre : dto.genres()) {
                byGenre.computeIfAbsent(genre, _ -> new ArrayList<>()).add(dto);
            }
        }
        for (final Map.Entry<String, List<MediaItemDto>> entry : byGenre.entrySet()) {
            final String slug = "genre-" + entry.getKey().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
            rows.add(CatalogRowDtoBuilder.builder()
                    .id(slug)
                    .title(entry.getKey())
                    .items(entry.getValue())
                    .build());
        }
        return List.copyOf(rows);
    }

    private Map<Long, PlaybackProgress> loadProgressMap(final Long userId, final List<MediaItem> items) {
        if (userId == null || items.isEmpty()) {
            return Map.of();
        }
        final List<Long> mediaIds = items.stream().map(MediaItem::getId).toList();
        return playbackProgressRepository.findByUserIdAndMediaItemIdIn(userId, mediaIds).stream()
                .collect(Collectors.toMap(
                        progress -> progress.getMediaItem().getId(),
                        Function.identity(),
                        (existing, replacement) -> replacement));
    }

    private static String normalizeFilter(final String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }
}
