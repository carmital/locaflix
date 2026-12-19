package com.locaflix.server.service;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.MediaProbeResultBuilder;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class BasicMediaProbeGateway implements MediaProbeGateway {

    @Override
    public MediaProbeResult probe(final Path mediaFile) {
        final String filename = mediaFile.getFileName().toString();
        final String ext = extractExtension(filename);
        final String lower = filename.toLowerCase(Locale.ROOT);

        final int width;
        final int height;
        final String resolutionBadge;
        if (lower.contains("2160p") || lower.contains("4k") || lower.contains("uhd")) {
            width = 3840;
            height = 2160;
            resolutionBadge = "4K Ultra HD";
        } else if (lower.contains("720p")) {
            width = 1280;
            height = 720;
            resolutionBadge = "720p";
        } else {
            width = 1920;
            height = 1080;
            resolutionBadge = "1080p";
        }

        final String videoCodec = (lower.contains("x265") || lower.contains("hevc") || lower.contains("h265"))
                ? "hevc"
                : "h264";
        final HdrFormat hdrFormat = lower.contains("dv") || lower.contains("dolby")
                ? HdrFormat.DOLBY_VISION
                : (lower.contains("hdr") ? HdrFormat.HDR10 : HdrFormat.SDR);

        return MediaProbeResultBuilder.builder()
                .containerFormat(ext)
                .videoCodec(videoCodec)
                .hdrFormat(hdrFormat)
                .audioCodec("aac")
                .audioChannels(2)
                .width(width)
                .height(height)
                .resolutionBadge(resolutionBadge)
                .durationSeconds(0.0)
                .bitrateBps(0L)
                .embeddedSubtitles(List.of())
                .build();
    }

    private static String extractExtension(final String filename) {
        final int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "mp4";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
