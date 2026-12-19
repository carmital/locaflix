package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StreamingDecisionService {

    public static final String SEGMENT_TYPE_FMP4 = "fmp4";
    public static final String SEGMENT_TYPE_MPEGTS = "mpegts";

    private static final Set<String> ANDROID_CONTAINERS = Set.of("mp4", "mkv", "webm", "m4v");
    private static final Set<String> ANDROID_VIDEO_CODECS = Set.of("h264", "hevc", "av1", "vp9");
    private static final Set<String> ANDROID_MOBILE_AUDIO_CODECS = Set.of("aac", "ac3", "eac3", "mp3", "opus", "flac");

    private static final Set<String> APPLE_DIRECT_CONTAINERS = Set.of("mp4", "mov", "m4v");
    private static final Set<String> APPLE_VIDEO_CODECS = Set.of("h264", "hevc");
    private static final Set<String> APPLE_AUDIO_CODECS = Set.of("aac", "ac3", "eac3", "mp3", "alac");

    private static final Set<String> WEB_DIRECT_CONTAINERS = Set.of("mp4", "webm");
    private static final Set<String> WEB_DIRECT_VIDEO_CODECS = Set.of("h264", "av1", "vp9");
    private static final Set<String> WEB_DIRECT_AUDIO_CODECS = Set.of("aac", "mp3", "opus", "flac");

    private final LocaflixMediaProperties mediaProperties;
    private final HardwareEncoderDetector hardwareEncoderDetector;

    public StreamingDecision evaluate(
            final MediaItem item,
            final ClientPlatform platform,
            final boolean isLan) {
        final String container = normalize(item.getContainerFormat());
        final String videoCodec = normalize(item.getVideoCodec());
        final String audioCodec = normalize(item.getAudioCodec());
        final long chunkBytes = mediaProperties.directPlayChunkBytes();

        if (!isLan) {
            return new StreamingDecision.HlsTranscode(
                    "WAN adaptive streaming required",
                    "h264",
                    "aac",
                    hardwareEncoderDetector.detectBestH264Encoder());
        }

        return switch (platform) {
            case ANDROID_TV -> evaluateAndroidTv(container, videoCodec, chunkBytes);
            case ANDROID -> evaluateAndroidMobile(container, videoCodec, audioCodec, chunkBytes);
            case IOS, APPLE_TV -> evaluateApple(container, videoCodec, audioCodec, chunkBytes);
            case WEB -> evaluateWeb(container, videoCodec, audioCodec, chunkBytes);
        };
    }

    public String resolveStreamUrl(final Long mediaId, final StreamingDecision decision) {
        return switch (decision) {
            case StreamingDecision.DirectPlay _ -> "/api/v1/media/" + mediaId + "/stream";
            case StreamingDecision.DirectStreamRemux _ -> "/api/v1/media/" + mediaId + "/hls/master.m3u8?mode=remux";
            case StreamingDecision.HlsTranscode _ -> "/api/v1/media/" + mediaId + "/hls/master.m3u8?mode=transcode";
        };
    }

    private StreamingDecision evaluateAndroidTv(
            final String container,
            final String videoCodec,
            final long chunkBytes) {
        if (ANDROID_CONTAINERS.contains(container) && ANDROID_VIDEO_CODECS.contains(videoCodec)) {
            return new StreamingDecision.DirectPlay(resolveMimeType(container), chunkBytes);
        }
        return new StreamingDecision.HlsTranscode(
                "Unsupported Android TV codec: " + videoCodec,
                "h264",
                "aac",
                hardwareEncoderDetector.detectBestH264Encoder());
    }

    private StreamingDecision evaluateAndroidMobile(
            final String container,
            final String videoCodec,
            final String audioCodec,
            final long chunkBytes) {
        if (ANDROID_CONTAINERS.contains(container) && ANDROID_VIDEO_CODECS.contains(videoCodec)) {
            if (ANDROID_MOBILE_AUDIO_CODECS.contains(audioCodec)) {
                return new StreamingDecision.DirectPlay(resolveMimeType(container), chunkBytes);
            }
            return new StreamingDecision.DirectStreamRemux(
                    "Remux audio (" + audioCodec + ") to AAC for Android mobile",
                    "aac",
                    SEGMENT_TYPE_FMP4);
        }
        return new StreamingDecision.HlsTranscode(
                "Unsupported Android mobile codec: " + videoCodec,
                "h264",
                "aac",
                hardwareEncoderDetector.detectBestH264Encoder());
    }

    private StreamingDecision evaluateApple(
            final String container,
            final String videoCodec,
            final String audioCodec,
            final long chunkBytes) {
        final boolean videoOk = APPLE_VIDEO_CODECS.contains(videoCodec);
        final boolean audioOk = APPLE_AUDIO_CODECS.contains(audioCodec);
        if (APPLE_DIRECT_CONTAINERS.contains(container) && videoOk && audioOk) {
            return new StreamingDecision.DirectPlay(resolveMimeType(container), chunkBytes);
        }
        if (videoOk) {
            final String targetAudio = audioOk ? "copy" : "aac";
            return new StreamingDecision.DirectStreamRemux(
                    "Remux " + container + " to fMP4 HLS for Apple AVPlayer (-c:v copy)",
                    targetAudio,
                    SEGMENT_TYPE_FMP4);
        }
        return new StreamingDecision.HlsTranscode(
                "Video codec " + videoCodec + " requires transcode for Apple AVPlayer",
                "h264",
                "aac",
                hardwareEncoderDetector.detectBestH264Encoder());
    }

    private StreamingDecision evaluateWeb(
            final String container,
            final String videoCodec,
            final String audioCodec,
            final long chunkBytes) {
        final boolean containerOk = WEB_DIRECT_CONTAINERS.contains(container);
        final boolean videoOk = WEB_DIRECT_VIDEO_CODECS.contains(videoCodec);
        final boolean audioOk = WEB_DIRECT_AUDIO_CODECS.contains(audioCodec);
        if (containerOk && videoOk && audioOk) {
            return new StreamingDecision.DirectPlay(resolveMimeType(container), chunkBytes);
        }
        if ("h264".equals(videoCodec)) {
            return new StreamingDecision.DirectStreamRemux(
                    "Remux H.264 " + container + " to HLS for browser playback",
                    audioOk ? "copy" : "aac",
                    SEGMENT_TYPE_MPEGTS);
        }
        return new StreamingDecision.HlsTranscode(
                "Browser requires H.264/AAC HLS transcode for " + videoCodec + "/" + audioCodec,
                "h264",
                "aac",
                hardwareEncoderDetector.detectBestH264Encoder());
    }

    public static String resolveMimeType(final String container) {
        return switch (normalize(container)) {
            case "mp4", "m4v" -> "video/mp4";
            case "mkv" -> "video/x-matroska";
            case "webm" -> "video/webm";
            case "mov" -> "video/quicktime";
            default -> "application/octet-stream";
        };
    }

    private static String normalize(final String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
