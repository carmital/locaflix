package com.locaflix.server.service;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.HlsSegmentResource;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class HlsStreamingService {

    public static final MediaType MEDIA_TYPE_M3U8 = MediaType.parseMediaType("application/vnd.apple.mpegurl;charset=UTF-8");
    public static final MediaType MEDIA_TYPE_MP4_INIT = MediaType.parseMediaType("video/mp4");
    public static final MediaType MEDIA_TYPE_FMP4_SEGMENT = MediaType.parseMediaType("video/iso.segment");
    public static final MediaType MEDIA_TYPE_MPEGTS_SEGMENT = MediaType.parseMediaType("video/mp2t");

    private static final Pattern SEGMENT_FILENAME_PATTERN = Pattern.compile("^segment_(\\d{5})\\.(m4s|ts)$");

    private final MediaItemRepository mediaItemRepository;
    private final StreamingDecisionService streamingDecisionService;
    private final VodPlaylistGenerator playlistGenerator;
    private final TranscodingService transcodingService;
    private final ContentAccessPolicy contentAccessPolicy;

    public String buildMasterPlaylist(
            final Long mediaId,
            final String rawMode,
            final String rawSegmentType,
            final ClientPlatform platform,
            final boolean isLan,
            final String streamToken) {
        final MediaItem item = loadMediaItem(mediaId);
        final ResolvedHlsProfile profile = resolveProfile(item, rawMode, rawSegmentType, platform, isLan);
        return playlistGenerator.generateMasterPlaylist(item, profile.mode(), profile.segmentType(), streamToken);
    }

    public String buildVariantPlaylist(
            final Long mediaId,
            final String rawQuality,
            final String rawMode,
            final String rawSegmentType,
            final ClientPlatform platform,
            final boolean isLan,
            final String streamToken) {
        TranscodeQuality.fromPathSegment(rawQuality);
        final MediaItem item = loadMediaItem(mediaId);
        final ResolvedHlsProfile profile = resolveProfile(item, rawMode, rawSegmentType, platform, isLan);
        return playlistGenerator.generateMediaPlaylist(
                item.getDurationSeconds(), profile.mode(), profile.segmentType(), streamToken);
    }

    public HlsSegmentResource loadInitFragment(
            final Long mediaId,
            final String rawQuality,
            final String rawMode,
            final String rawSegmentType,
            final ClientPlatform platform,
            final boolean isLan) {
        final TranscodeQuality quality = TranscodeQuality.fromPathSegment(rawQuality);
        final MediaItem item = loadMediaItem(mediaId);
        final ResolvedHlsProfile profile = resolveProfile(item, rawMode, rawSegmentType, platform, isLan);

        final Path initFile = transcodingService.ensureInitSegmentReady(
                item,
                profile.mode(),
                quality,
                StreamingDecisionService.SEGMENT_TYPE_FMP4,
                profile.targetAudioCodec());
        return toSegmentResource(initFile, MEDIA_TYPE_MP4_INIT);
    }

    public HlsSegmentResource loadMediaSegment(
            final Long mediaId,
            final String rawQuality,
            final String segmentFilename,
            final String rawMode,
            final String rawSegmentType,
            final ClientPlatform platform,
            final boolean isLan) {
        final TranscodeQuality quality = TranscodeQuality.fromPathSegment(rawQuality);
        final Matcher matcher = SEGMENT_FILENAME_PATTERN.matcher(segmentFilename == null ? "" : segmentFilename);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid HLS segment filename: " + segmentFilename);
        }

        final int segmentIndex = Integer.parseInt(matcher.group(1));
        final String extension = matcher.group(2);
        final String requestedSegmentType = "m4s".equals(extension)
                ? StreamingDecisionService.SEGMENT_TYPE_FMP4
                : StreamingDecisionService.SEGMENT_TYPE_MPEGTS;

        final MediaItem item = loadMediaItem(mediaId);
        final ResolvedHlsProfile profile = resolveProfile(item, rawMode, rawSegmentType, platform, isLan);

        final Path segmentFile = transcodingService.ensureSegmentReady(
                item,
                profile.mode(),
                quality,
                requestedSegmentType,
                profile.targetAudioCodec(),
                segmentIndex);
        final MediaType contentType = "m4s".equals(extension) ? MEDIA_TYPE_FMP4_SEGMENT : MEDIA_TYPE_MPEGTS_SEGMENT;
        return toSegmentResource(segmentFile, contentType);
    }

    private MediaItem loadMediaItem(final Long mediaId) {
        final MediaItem item = mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
        contentAccessPolicy.assertCurrentUserCanAccess(item);
        return item;
    }

    private ResolvedHlsProfile resolveProfile(
            final MediaItem item,
            final String rawMode,
            final String rawSegmentType,
            final ClientPlatform platform,
            final boolean isLan) {
        final StreamingDecision decision = streamingDecisionService.evaluate(item, platform, isLan);
        final TranscodeMode mode;
        if (rawMode != null && !rawMode.isBlank()) {
            mode = TranscodeMode.fromQueryParam(rawMode);
        } else {
            mode = switch (decision) {
                case StreamingDecision.DirectStreamRemux _ -> TranscodeMode.REMUX;
                case StreamingDecision.DirectPlay _, StreamingDecision.HlsTranscode _ -> TranscodeMode.TRANSCODE;
            };
        }

        final String defaultSegmentType = switch (decision) {
            case StreamingDecision.DirectStreamRemux(_, _, final var segType) when mode == TranscodeMode.REMUX -> segType;
            default -> VodPlaylistGenerator.normalizeSegmentType(mode, null);
        };
        final String segmentType = (rawSegmentType != null && !rawSegmentType.isBlank())
                ? VodPlaylistGenerator.normalizeSegmentType(mode, rawSegmentType)
                : defaultSegmentType;

        final String targetAudioCodec = switch (decision) {
            case StreamingDecision.DirectStreamRemux(_, final var audio, _) when mode == TranscodeMode.REMUX -> audio;
            default -> "aac";
        };

        return new ResolvedHlsProfile(mode, segmentType, targetAudioCodec);
    }

    private static HlsSegmentResource toSegmentResource(final Path file, final MediaType contentType) {
        try {
            final long size = Files.size(file);
            return new HlsSegmentResource(new FileSystemResource(file), contentType, size);
        } catch (final IOException ex) {
            throw new ResourceNotFoundException("HLS segment file is no longer available: " + file.getFileName());
        }
    }

    private record ResolvedHlsProfile(TranscodeMode mode, String segmentType, String targetAudioCodec) {}
}
