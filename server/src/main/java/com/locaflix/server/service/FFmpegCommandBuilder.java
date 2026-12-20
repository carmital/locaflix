package com.locaflix.server.service;

import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.TranscodeCommandSpec;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class FFmpegCommandBuilder {

    private static final int KEYFRAME_INTERVAL_FRAMES = 72;

    public List<String> buildCommand(final TranscodeCommandSpec spec) {
        final List<String> cmd = new ArrayList<>();
        cmd.add(spec.ffmpegBinary());
        cmd.add("-hide_banner");
        cmd.add("-loglevel");
        cmd.add("warning");

        if (spec.startSegmentIndex() > 0) {
            final double startSeconds = spec.startSegmentIndex() * spec.segmentDurationSeconds();
            cmd.add("-ss");
            cmd.add(String.format(Locale.ROOT, "%.3f", startSeconds));
            cmd.add("-copyts");
            cmd.add("-start_at_zero");
        }

        cmd.add("-i");
        cmd.add(spec.inputFile().toAbsolutePath().normalize().toString());
        cmd.add("-map");
        cmd.add("0:v:0");
        cmd.add("-map");
        cmd.add("0:a:0?");

        final boolean isFmp4 = StreamingDecisionService.SEGMENT_TYPE_FMP4.equals(spec.segmentType());
        final String segmentExt = isFmp4 ? ".m4s" : ".ts";

        if (spec.mode() == TranscodeMode.REMUX) {
            appendRemuxArgs(cmd, spec);
        } else {
            appendTranscodeArgs(cmd, spec);
        }

        final Path outputDir = spec.outputDir().toAbsolutePath().normalize();
        cmd.add("-f");
        cmd.add("hls");
        cmd.add("-hls_time");
        cmd.add(formatDuration(spec.segmentDurationSeconds()));
        cmd.add("-hls_list_size");
        cmd.add("0");
        cmd.add("-hls_segment_type");
        cmd.add(isFmp4 ? "fmp4" : "mpegts");
        cmd.add("-start_number");
        cmd.add(String.valueOf(spec.startSegmentIndex()));
        if (isFmp4) {
            cmd.add("-hls_fmp4_init_filename");
            cmd.add(VodPlaylistGenerator.INIT_FILENAME);
        }
        cmd.add("-hls_segment_filename");
        cmd.add(outputDir.resolve("segment_%05d" + segmentExt).toString());
        cmd.add(outputDir.resolve("live.m3u8").toString());

        return List.copyOf(cmd);
    }

    private static void appendRemuxArgs(final List<String> cmd, final TranscodeCommandSpec spec) {
        cmd.add("-c:v");
        cmd.add("copy");
        if ("copy".equals(spec.targetAudioCodec())) {
            cmd.add("-c:a");
            cmd.add("copy");
        } else {
            cmd.add("-c:a");
            cmd.add("aac");
            cmd.add("-b:a");
            cmd.add("192k");
            cmd.add("-ac");
            cmd.add("2");
        }
    }

    private static void appendTranscodeArgs(final List<String> cmd, final TranscodeCommandSpec spec) {
        final TranscodeQuality targetQuality = spec.quality() == TranscodeQuality.ORIGINAL
                ? TranscodeQuality.P1080
                : spec.quality();

        switch (spec.videoEncoder()) {
            case HardwareEncoderDetector.ENCODER_NVENC -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_NVENC);
                cmd.add("-preset");
                cmd.add("p4");
                cmd.add("-rc");
                cmd.add("vbr");
                cmd.add("-cq");
                cmd.add("23");
            }
            case HardwareEncoderDetector.ENCODER_QSV -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_QSV);
                cmd.add("-preset");
                cmd.add("veryfast");
            }
            case HardwareEncoderDetector.ENCODER_AMF -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_AMF);
                cmd.add("-quality");
                cmd.add("balanced");
            }
            case HardwareEncoderDetector.ENCODER_VIDEOTOOLBOX -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_VIDEOTOOLBOX);
                cmd.add("-realtime");
                cmd.add("true");
            }
            case HardwareEncoderDetector.ENCODER_VAAPI -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_VAAPI);
            }
            default -> {
                cmd.add("-c:v");
                cmd.add(HardwareEncoderDetector.ENCODER_SOFTWARE_FALLBACK);
                cmd.add("-preset");
                cmd.add("veryfast");
                cmd.add("-crf");
                cmd.add("23");
            }
        }

        final int videoBitrateK = Math.max(500, targetQuality.videoBitrateBps() / 1000);
        final int maxRateK = (int) Math.round(videoBitrateK * 1.2);
        final int bufSizeK = videoBitrateK * 2;
        final int audioBitrateK = Math.max(96, targetQuality.audioBitrateBps() / 1000);

        cmd.add("-vf");
        cmd.add("scale=-2:" + targetQuality.height());
        cmd.add("-pix_fmt");
        cmd.add("yuv420p");
        cmd.add("-b:v");
        cmd.add(videoBitrateK + "k");
        cmd.add("-maxrate");
        cmd.add(maxRateK + "k");
        cmd.add("-bufsize");
        cmd.add(bufSizeK + "k");
        cmd.add("-g");
        cmd.add(String.valueOf(KEYFRAME_INTERVAL_FRAMES));
        cmd.add("-keyint_min");
        cmd.add(String.valueOf(KEYFRAME_INTERVAL_FRAMES));
        cmd.add("-sc_threshold");
        cmd.add("0");

        cmd.add("-c:a");
        cmd.add("aac");
        cmd.add("-b:a");
        cmd.add(audioBitrateK + "k");
        cmd.add("-ac");
        cmd.add("2");
    }

    private static String formatDuration(final double durationSeconds) {
        if (Math.floor(durationSeconds) == durationSeconds) {
            return String.valueOf((int) durationSeconds);
        }
        return String.format(Locale.ROOT, "%.3f", durationSeconds);
    }
}
