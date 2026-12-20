package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VodPlaylistGenerator {

    public static final String INIT_FILENAME = "init.mp4";
    private static final String SEGMENT_PREFIX = "segment_";
    private static final double MIN_SEGMENT_DURATION = 0.1;

    private final LocaflixTranscodeProperties transcodeProperties;

    public String generateMasterPlaylist(
            final MediaItem item,
            final TranscodeMode mode,
            final String segmentType,
            final String streamToken) {
        final String normalizedSegmentType = normalizeSegmentType(mode, segmentType);
        final boolean isFmp4 = StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(normalizedSegmentType);

        final StringBuilder playlist = new StringBuilder();
        playlist.append("#EXTM3U\n");
        playlist.append("#EXT-X-VERSION:").append(isFmp4 ? 7 : 3).append('\n');
        if (isFmp4) {
            playlist.append("#EXT-X-INDEPENDENT-SEGMENTS\n");
        }

        final String querySuffix = buildQuerySuffix(mode, normalizedSegmentType, streamToken);

        if (mode == TranscodeMode.REMUX) {
            final long bandwidth = item.getBitrateBps() > 0 ? item.getBitrateBps() : 12_000_000L;
            final int width = item.getWidth() > 0 ? item.getWidth() : 1920;
            final int height = item.getHeight() > 0 ? item.getHeight() : 1080;
            final String codecs = resolveRemuxCodecs(item.getVideoCodec());
            playlist.append(String.format(
                    Locale.ROOT,
                    "#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%dx%d,CODECS=\"%s\"\n",
                    bandwidth, width, height, codecs));
            playlist.append(TranscodeQuality.ORIGINAL.profileName())
                    .append("/index.m3u8")
                    .append(querySuffix)
                    .append('\n');
        } else {
            final List<TranscodeQuality> ladder = TranscodeQuality.transcodeLadderForSourceHeight(item.getHeight());
            for (final TranscodeQuality quality : ladder) {
                playlist.append(String.format(
                        Locale.ROOT,
                        "#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%dx%d,CODECS=\"%s\"\n",
                        quality.totalBandwidthBps(),
                        quality.width(),
                        quality.height(),
                        quality.codecsAttribute()));
                playlist.append(quality.profileName())
                        .append("/index.m3u8")
                        .append(querySuffix)
                        .append('\n');
            }
        }

        return playlist.toString();
    }

    public String generateMediaPlaylist(
            final double durationSeconds,
            final TranscodeMode mode,
            final String segmentType,
            final String streamToken) {
        final double segmentDuration = transcodeProperties.segmentDurationSeconds();
        final String normalizedSegmentType = normalizeSegmentType(mode, segmentType);
        final boolean isFmp4 = StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(normalizedSegmentType);
        final String extension = isFmp4 ? ".m4s" : ".ts";
        final String querySuffix = buildQuerySuffix(mode, normalizedSegmentType, streamToken);

        final double effectiveDuration = durationSeconds > 0.0 ? durationSeconds : segmentDuration;
        final int segmentCount = calculateSegmentCount(effectiveDuration, segmentDuration);
        final int targetDuration = (int) Math.ceil(segmentDuration) + 1;

        final StringBuilder playlist = new StringBuilder(segmentCount * 64 + 256);
        playlist.append("#EXTM3U\n");
        playlist.append("#EXT-X-VERSION:").append(isFmp4 ? 7 : 3).append('\n');
        playlist.append("#EXT-X-TARGETDURATION:").append(targetDuration).append('\n');
        playlist.append("#EXT-X-MEDIA-SEQUENCE:0\n");
        playlist.append("#EXT-X-PLAYLIST-TYPE:VOD\n");
        if (isFmp4) {
            playlist.append("#EXT-X-MAP:URI=\"")
                    .append(INIT_FILENAME)
                    .append(querySuffix)
                    .append("\"\n");
        }

        for (int index = 0; index < segmentCount; index++) {
            final double remaining = effectiveDuration - (index * segmentDuration);
            final double entryDuration = Math.max(MIN_SEGMENT_DURATION, Math.min(segmentDuration, remaining));
            playlist.append(String.format(Locale.ROOT, "#EXTINF:%.3f,\n", entryDuration));
            playlist.append(formatSegmentFilename(index, extension))
                    .append(querySuffix)
                    .append('\n');
        }

        playlist.append("#EXT-X-ENDLIST\n");
        return playlist.toString();
    }

    public int calculateSegmentCount(final double durationSeconds) {
        return calculateSegmentCount(durationSeconds, transcodeProperties.segmentDurationSeconds());
    }

    public static int calculateSegmentCount(final double durationSeconds, final double segmentDurationSeconds) {
        if (durationSeconds <= 0.0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(durationSeconds / segmentDurationSeconds));
    }

    public static String formatSegmentFilename(final int segmentIndex, final String extension) {
        return String.format(Locale.ROOT, "%s%05d%s", SEGMENT_PREFIX, segmentIndex, extension);
    }

    public static String normalizeSegmentType(final TranscodeMode mode, final String segmentType) {
        if (segmentType != null && !segmentType.isBlank()) {
            final String normalized = segmentType.trim().toLowerCase(Locale.ROOT);
            if (StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(normalized)
                    || StreamingDecisionService.SEGMENT_TYPE_MPEGTS.equals(normalized)) {
                return normalized;
            }
        }
        return mode == TranscodeMode.REMUX
                ? StreamingDecisionService.SEGMENT_TYPE_FMP4
                : StreamingDecisionService.SEGMENT_TYPE_MPEGTS;
    }

    private static String buildQuerySuffix(
            final TranscodeMode mode,
            final String segmentType,
            final String streamToken) {
        final StringBuilder query = new StringBuilder("?mode=")
                .append(mode.queryValue())
                .append("&segmentType=")
                .append(segmentType);
        if (streamToken != null && !streamToken.isBlank()) {
            query.append("&streamToken=")
                    .append(URLEncoder.encode(streamToken, StandardCharsets.UTF_8));
        }
        return query.toString();
    }

    private static String resolveRemuxCodecs(final String videoCodec) {
        final String normalized = videoCodec == null ? "" : videoCodec.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "hevc", "h265" -> "hvc1.1.6.L120.90,mp4a.40.2";
            default -> "avc1.640028,mp4a.40.2";
        };
    }
}
