package com.locaflix.server.mapper;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.SeasonDetailDto;
import com.locaflix.server.dto.SeriesDetailDto;
import com.locaflix.server.dto.SubtitleTrackDto;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CatalogMapper {

    SubtitleTrackDto toSubtitleTrackDto(final SubtitleTrack entity);

    List<SubtitleTrackDto> toSubtitleTrackDtos(final List<SubtitleTrack> entities);

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "genres", expression = "java(entity.getGenreList())")
    @Mapping(target = "posterUrl", expression = "java(resolvePublicArtworkUrl(entity.getId(), entity.getPosterUrl(), \"poster\"))")
    @Mapping(target = "backdropUrl", expression = "java(resolvePublicArtworkUrl(entity.getId(), entity.getBackdropUrl(), \"backdrop\"))")
    @Mapping(target = "subtitles", source = "entity.subtitleTracks")
    @Mapping(target = "streamingMode", source = "streamingMode")
    @Mapping(target = "streamUrl", source = "streamUrl")
    @Mapping(target = "resumePositionSeconds", source = "resumePositionSeconds")
    @Mapping(target = "lastClientPlatform", source = "lastClientPlatform")
    @Mapping(target = "seriesId", expression = "java(entity.getSeason() != null && entity.getSeason().getSeries() != null ? entity.getSeason().getSeries().getId() : null)")
    @Mapping(target = "seasonNumber", expression = "java(entity.getSeason() != null ? entity.getSeason().getSeasonNumber() : null)")
    MediaItemDto toMediaItemDto(
            final MediaItem entity,
            final StreamingMode streamingMode,
            final String streamUrl,
            final Double resumePositionSeconds,
            final ClientPlatform lastClientPlatform);

    default String resolvePublicArtworkUrl(
            final Long mediaId,
            final String storedUrl,
            final String artworkType) {
        if (storedUrl != null && !storedUrl.isBlank()) {
            final String trimmed = storedUrl.trim();
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("/api/")) {
                return trimmed;
            }
        }
        return mediaId != null ? "/api/v1/media/" + mediaId + "/artwork/" + artworkType : null;
    }

    @Mapping(target = "episodes", source = "episodes")
    SeasonDetailDto toSeasonDetailDto(final Season entity, final List<MediaItemDto> episodes);

    @Mapping(target = "seasons", source = "seasons")
    SeriesDetailDto toSeriesDetailDto(final Series entity, final List<SeasonDetailDto> seasons);
}
