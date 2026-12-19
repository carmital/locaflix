package com.locaflix.server.service;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.dto.EnrichedMetadata;
import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.NfoMetadata;
import com.locaflix.server.dto.ParsedMediaFilename;
import com.locaflix.server.dto.ProbedSubtitleTrack;
import com.locaflix.server.dto.ScannedMediaCandidate;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaPersistenceService {

    private final MediaItemRepository mediaItemRepository;
    private final SeriesRepository seriesRepository;
    private final SeasonRepository seasonRepository;

    @Transactional
    public int persistBatch(final List<ScannedMediaCandidate> candidates) {
        int persistedCount = 0;
        for (final ScannedMediaCandidate candidate : candidates) {
            upsertCandidate(candidate);
            persistedCount++;
        }
        return persistedCount;
    }

    private void upsertCandidate(final ScannedMediaCandidate candidate) {
        final String normalizedPath = candidate.absoluteFilePath().toAbsolutePath().normalize().toString();
        final MediaItem item = mediaItemRepository.findByFilePath(normalizedPath).orElseGet(MediaItem::new);

        final ParsedMediaFilename parsed = candidate.parsedFilename();
        final NfoMetadata nfo = candidate.nfoMetadata();
        final EnrichedMetadata enriched = candidate.enrichedMetadata();
        final MediaProbeResult probe = candidate.probeResult();

        item.setFilePath(normalizedPath);
        item.setFileSizeBytes(candidate.fileSizeBytes());
        item.setMediaType(parsed.mediaType());
        item.setTitle(firstNonBlank(
                nfo != null ? nfo.title() : null,
                parsed.mediaType() == MediaType.MOVIE && enriched != null ? enriched.title() : null,
                parsed.title()));
        item.setOverview(firstNonBlank(
                nfo != null ? nfo.overview() : null,
                enriched != null ? enriched.overview() : null,
                item.getOverview()));
        item.setReleaseYear(firstNonNull(
                nfo != null ? nfo.releaseYear() : null,
                parsed.releaseYear(),
                enriched != null ? enriched.releaseYear() : null));
        item.setAgeRating(firstNonBlank(
                nfo != null ? nfo.ageRating() : null,
                enriched != null ? enriched.ageRating() : null,
                item.getAgeRating()));

        if (nfo != null && !nfo.genres().isEmpty()) {
            item.setGenreList(nfo.genres());
        } else if (enriched != null && !enriched.genres().isEmpty()) {
            item.setGenreList(enriched.genres());
        }

        item.setContainerFormat(probe.containerFormat());
        item.setVideoCodec(probe.videoCodec());
        item.setHdrFormat(probe.hdrFormat());
        item.setAudioCodec(probe.audioCodec());
        item.setAudioChannels(probe.audioChannels());
        item.setWidth(probe.width());
        item.setHeight(probe.height());
        item.setResolutionBadge(probe.resolutionBadge());
        item.setDurationSeconds(probe.durationSeconds());
        item.setBitrateBps(probe.bitrateBps());

        item.setPosterUrl(firstNonBlank(
                candidate.posterUrl(),
                enriched != null ? enriched.posterUrl() : null,
                item.getPosterUrl()));
        item.setBackdropUrl(firstNonBlank(
                candidate.backdropUrl(),
                enriched != null ? enriched.backdropUrl() : null,
                item.getBackdropUrl()));

        if (parsed.mediaType() == MediaType.EPISODE) {
            final String seriesTitle = firstNonBlank(
                    candidate.seriesNfoMetadata() != null ? candidate.seriesNfoMetadata().title() : null,
                    parsed.seriesTitle(),
                    parsed.title());
            final int seasonNumber = firstNonNull(
                    nfo != null ? nfo.seasonNumber() : null,
                    parsed.seasonNumber(),
                    1);
            final int episodeNumber = firstNonNull(
                    nfo != null ? nfo.episodeNumber() : null,
                    parsed.episodeNumber(),
                    1);

            final Series series = findOrCreateSeries(seriesTitle, candidate.seriesNfoMetadata(), enriched, candidate);
            final Season season = findOrCreateSeason(series, seasonNumber);
            item.setSeason(season);
            item.setEpisodeNumber(episodeNumber);
        } else {
            item.setSeason(null);
            item.setEpisodeNumber(null);
        }

        item.getSubtitleTracks().clear();
        int nextExternalIndex = 0;
        for (final ProbedSubtitleTrack embedded : probe.embeddedSubtitles()) {
            item.addSubtitleTrack(new SubtitleTrack(
                    embedded.streamIndex(),
                    embedded.languageCode(),
                    embedded.label(),
                    embedded.codec(),
                    true,
                    null));
            nextExternalIndex = Math.max(nextExternalIndex, embedded.streamIndex() + 1);
        }
        for (final ScannedMediaCandidate.ExternalSubtitleCandidate external : candidate.externalSubtitles()) {
            item.addSubtitleTrack(new SubtitleTrack(
                    nextExternalIndex++,
                    external.languageCode(),
                    external.label(),
                    external.codec(),
                    false,
                    external.filePath().toAbsolutePath().normalize().toString()));
        }

        mediaItemRepository.save(item);
        log.debug("Indexed media title='{}' type={} path={}", item.getTitle(), item.getMediaType(), normalizedPath);
    }

    private Series findOrCreateSeries(
            final String seriesTitle,
            final NfoMetadata seriesNfo,
            final EnrichedMetadata enriched,
            final ScannedMediaCandidate candidate) {
        return seriesRepository.findByTitleIgnoreCase(seriesTitle).orElseGet(() -> {
            final Series created = new Series(seriesTitle);
            created.setOverview(firstNonBlank(
                    seriesNfo != null ? seriesNfo.overview() : null,
                    enriched != null ? enriched.overview() : null,
                    null));
            created.setReleaseYear(firstNonNull(
                    seriesNfo != null ? seriesNfo.releaseYear() : null,
                    enriched != null ? enriched.releaseYear() : null,
                    null));
            created.setAgeRating(seriesNfo != null ? seriesNfo.ageRating() : null);
            created.setPosterUrl(firstNonBlank(
                    candidate.posterUrl(),
                    enriched != null ? enriched.posterUrl() : null,
                    null));
            created.setBackdropUrl(firstNonBlank(
                    candidate.backdropUrl(),
                    enriched != null ? enriched.backdropUrl() : null,
                    null));
            return seriesRepository.save(created);
        });
    }

    private Season findOrCreateSeason(final Series series, final int seasonNumber) {
        return seasonRepository.findBySeriesIdAndSeasonNumber(series.getId(), seasonNumber)
                .orElseGet(() -> seasonRepository.save(new Season(series, seasonNumber, "Season " + seasonNumber)));
    }

    private static String firstNonBlank(final String first, final String second, final String third) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return (third != null && !third.isBlank()) ? third : null;
    }

    private static Integer firstNonNull(final Integer first, final Integer second, final Integer third) {
        if (first != null) {
            return first;
        }
        return second != null ? second : third;
    }
}
