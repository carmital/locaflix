package com.locaflix.server.dto;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.StreamingMode;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Objects;

@RecordBuilder
public record MediaItemDto(
        Long id,
        MediaType mediaType,
        String title,
        String overview,
        String containerFormat,
        String videoCodec,
        HdrFormat hdrFormat,
        String audioCodec,
        int audioChannels,
        int width,
        int height,
        String resolutionBadge,
        double durationSeconds,
        Integer releaseYear,
        String ageRating,
        List<String> genres,
        String posterUrl,
        String backdropUrl,
        StreamingMode streamingMode,
        String streamUrl,
        List<SubtitleTrackDto> subtitles,
        Double resumePositionSeconds,
        ClientPlatform lastClientPlatform,
        Long seriesId,
        Integer seasonNumber,
        Integer episodeNumber
) {
    public MediaItemDto {
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(streamingMode, "streamingMode must not be null");
        Objects.requireNonNull(streamUrl, "streamUrl must not be null");
        genres = genres == null ? List.of() : List.copyOf(genres);
        subtitles = subtitles == null ? List.of() : List.copyOf(subtitles);
    }
}
