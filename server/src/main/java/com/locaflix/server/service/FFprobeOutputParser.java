package com.locaflix.server.service;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.dto.FFprobeOutput;
import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.MediaProbeResultBuilder;
import com.locaflix.server.dto.ProbedSubtitleTrack;
import com.locaflix.server.dto.ProbedSubtitleTrackBuilder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class FFprobeOutputParser {

    private final ObjectMapper objectMapper;

    public MediaProbeResult parse(final String jsonPayload, final Path sourceFile) {
        final FFprobeOutput output = objectMapper.readValue(jsonPayload, FFprobeOutput.class);
        return toMediaProbeResult(output, sourceFile);
    }

    public MediaProbeResult toMediaProbeResult(final FFprobeOutput output, final Path sourceFile) {
        final Optional<FFprobeOutput.FFprobeStream> videoStream = output.streams().stream()
                .filter(s -> "video".equalsIgnoreCase(s.codecType()))
                .findFirst();
        final Optional<FFprobeOutput.FFprobeStream> audioStream = output.streams().stream()
                .filter(s -> "audio".equalsIgnoreCase(s.codecType()))
                .findFirst();

        final String fallbackExtension = sourceFile != null && sourceFile.getFileName() != null
                ? MediaFilenameParser.extractExtension(sourceFile.getFileName().toString()).orElse("mp4")
                : "mp4";
        final String container = resolveContainer(output.format(), fallbackExtension);

        final int width = videoStream.map(FFprobeOutput.FFprobeStream::width).orElse(1920);
        final int height = videoStream.map(FFprobeOutput.FFprobeStream::height).orElse(1080);
        final String videoCodec = videoStream
                .map(FFprobeOutput.FFprobeStream::codecName)
                .map(FFprobeOutputParser::normalizeCodec)
                .orElse("h264");
        final HdrFormat hdrFormat = videoStream.map(FFprobeOutputParser::detectHdrFormat).orElse(HdrFormat.SDR);

        final String audioCodec = audioStream
                .map(FFprobeOutput.FFprobeStream::codecName)
                .map(FFprobeOutputParser::normalizeCodec)
                .orElse("aac");
        final int audioChannels = audioStream.map(FFprobeOutput.FFprobeStream::channels).orElse(2);

        final double durationSeconds = parseDouble(output.format() != null ? output.format().duration() : null);
        final long bitrateBps = parseLong(output.format() != null ? output.format().bitRate() : null);

        final List<ProbedSubtitleTrack> subtitles = extractSubtitles(output.streams());

        return MediaProbeResultBuilder.builder()
                .containerFormat(container)
                .videoCodec(videoCodec)
                .hdrFormat(hdrFormat)
                .audioCodec(audioCodec)
                .audioChannels(audioChannels)
                .width(width)
                .height(height)
                .resolutionBadge(MediaItem.deriveResolutionBadge(width, height))
                .durationSeconds(durationSeconds)
                .bitrateBps(bitrateBps)
                .embeddedSubtitles(subtitles)
                .build();
    }

    private static List<ProbedSubtitleTrack> extractSubtitles(final List<FFprobeOutput.FFprobeStream> streams) {
        final List<ProbedSubtitleTrack> tracks = new ArrayList<>();
        for (final FFprobeOutput.FFprobeStream stream : streams) {
            if (!"subtitle".equalsIgnoreCase(stream.codecType())) {
                continue;
            }
            final Map<String, String> tags = stream.tags();
            final String language = tags.getOrDefault("language", "und").toLowerCase(Locale.ROOT);
            final String title = tags.get("title");
            final String label = (title != null && !title.isBlank())
                    ? title
                    : language.toUpperCase(Locale.ROOT);
            final String codec = stream.codecName() != null ? normalizeCodec(stream.codecName()) : "subrip";

            tracks.add(ProbedSubtitleTrackBuilder.builder()
                    .streamIndex(stream.index())
                    .languageCode(language)
                    .label(label)
                    .codec(codec)
                    .build());
        }
        return List.copyOf(tracks);
    }

    private static HdrFormat detectHdrFormat(final FFprobeOutput.FFprobeStream videoStream) {
        final boolean hasDolbyVisionSideData = videoStream.sideDataList().stream()
                .map(FFprobeOutput.FFprobeSideData::sideDataType)
                .filter(type -> type != null)
                .map(type -> type.toLowerCase(Locale.ROOT))
                .anyMatch(type -> type.contains("dovi") || type.contains("dolby vision"));
        if (hasDolbyVisionSideData) {
            return HdrFormat.DOLBY_VISION;
        }
        final String transfer = videoStream.colorTransfer() != null
                ? videoStream.colorTransfer().toLowerCase(Locale.ROOT)
                : "";
        if ("smpte2084".equals(transfer) || "arib-std-b67".equals(transfer)) {
            return HdrFormat.HDR10;
        }
        return HdrFormat.SDR;
    }

    private static String resolveContainer(final FFprobeOutput.FFprobeFormat format, final String fallbackExtension) {
        if (format == null || format.formatName() == null || format.formatName().isBlank()) {
            return fallbackExtension;
        }
        final String lower = format.formatName().toLowerCase(Locale.ROOT);
        if (lower.contains("matroska")) {
            return "webm".equals(fallbackExtension) ? "webm" : "mkv";
        }
        if (lower.contains("mp4") || lower.contains("mov")) {
            return "mov".equals(fallbackExtension) ? "mov" : "mp4";
        }
        return fallbackExtension;
    }

    private static String normalizeCodec(final String rawCodec) {
        final String lower = rawCodec.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "h265", "hev1", "hvc1" -> "hevc";
            case "avc", "avc1" -> "h264";
            case "av01" -> "av1";
            default -> lower;
        };
    }

    private static double parseDouble(final String value) {
        if (value == null || value.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (final NumberFormatException _) {
            return 0.0;
        }
    }

    private static long parseLong(final String value) {
        if (value == null || value.isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (final NumberFormatException _) {
            return 0L;
        }
    }
}
