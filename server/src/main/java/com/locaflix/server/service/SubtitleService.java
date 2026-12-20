package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.exception.TranscodeException;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SubtitleTrackRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubtitleService {

    public static final MediaType MEDIA_TYPE_WEBVTT = MediaType.parseMediaType("text/vtt;charset=UTF-8");
    private static final Duration EXTRACTION_TIMEOUT = Duration.ofSeconds(30);

    private final MediaItemRepository mediaItemRepository;
    private final SubtitleTrackRepository subtitleTrackRepository;
    private final SrtToWebVttConverter srtConverter;
    private final StructuredSubprocessRunner subprocessRunner;
    private final LocaflixMediaProperties mediaProperties;
    private final LocaflixTranscodeProperties transcodeProperties;

    public String loadWebVtt(final Long mediaId, final int trackIndex) {
        if (trackIndex < 0) {
            throw new IllegalArgumentException("Subtitle trackIndex must not be negative");
        }

        final MediaItem mediaItem = mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
        final SubtitleTrack track = subtitleTrackRepository
                .findByMediaItemIdAndStreamIndex(mediaId, trackIndex)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Subtitle track not found: mediaId=" + mediaId + ", trackIndex=" + trackIndex));

        final Path cacheFile = resolveCacheFile(mediaId, trackIndex);
        if (Files.isRegularFile(cacheFile)) {
            return readUtf8File(cacheFile);
        }

        if (!track.isEmbedded()) {
            return convertAndCacheExternalSubtitle(track, cacheFile);
        }

        return extractAndCacheEmbeddedSubtitle(mediaItem, track, cacheFile);
    }

    private String convertAndCacheExternalSubtitle(final SubtitleTrack track, final Path cacheFile) {
        if (track.getExternalFilePath() == null || track.getExternalFilePath().isBlank()) {
            throw new ResourceNotFoundException("External subtitle path is missing for trackIndex=" + track.getStreamIndex());
        }
        final Path externalPath = Path.of(track.getExternalFilePath()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(externalPath)) {
            throw new ResourceNotFoundException("External subtitle file not found: " + externalPath.getFileName());
        }

        final String rawSubtitle = readUtf8File(externalPath);
        final String vttContent = srtConverter.convert(rawSubtitle);
        writeCacheFile(cacheFile, vttContent);
        return vttContent;
    }

    private String extractAndCacheEmbeddedSubtitle(
            final MediaItem mediaItem,
            final SubtitleTrack track,
            final Path cacheFile) {
        final Path mediaFile = Path.of(mediaItem.getFilePath()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(mediaFile)) {
            throw new ResourceNotFoundException("Media source file not found for subtitle extraction: mediaId=" + mediaItem.getId());
        }

        ensureParentDirectory(cacheFile);
        final List<String> command = List.of(
                transcodeProperties.ffmpegBinary(),
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-i", mediaFile.toString(),
                "-map", "0:" + track.getStreamIndex(),
                "-c:s", "webvtt",
                cacheFile.toString());

        log.info("Extracting embedded subtitle mediaId={} streamIndex={}", mediaItem.getId(), track.getStreamIndex());
        final SubprocessResult result = subprocessRunner.run(command, EXTRACTION_TIMEOUT);
        if (!result.isSuccess() || !Files.isRegularFile(cacheFile)) {
            throw new TranscodeException("Failed to extract embedded subtitle stream " + track.getStreamIndex()
                    + ": " + result.stderr().trim());
        }
        return readUtf8File(cacheFile);
    }

    private Path resolveCacheFile(final Long mediaId, final int trackIndex) {
        final Path subtitleRoot = Path.of(mediaProperties.scratchDir())
                .toAbsolutePath()
                .normalize()
                .resolve("subtitles")
                .normalize();
        final Path resolved = subtitleRoot.resolve("media-" + mediaId + "-track-" + trackIndex + ".vtt").normalize();
        if (!resolved.startsWith(subtitleRoot)) {
            throw new IllegalArgumentException("Invalid subtitle cache path");
        }
        return resolved;
    }

    private static void ensureParentDirectory(final Path file) {
        try {
            Files.createDirectories(file.getParent());
        } catch (final IOException ex) {
            throw new TranscodeException("Unable to create subtitle cache directory", ex);
        }
    }

    private static void writeCacheFile(final Path file, final String content) {
        ensureParentDirectory(file);
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (final IOException ex) {
            log.debug("Failed to cache converted WebVTT at {}: {}", file, ex.getMessage());
        }
    }

    private static String readUtf8File(final Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (final IOException ex) {
            throw new TranscodeException("Unable to read subtitle file: " + file.getFileName(), ex);
        }
    }
}
