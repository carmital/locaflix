package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.domain.TranscodeQuality;
import com.locaflix.server.dto.TranscodeCommandSpec;
import com.locaflix.server.dto.TranscodeCommandSpecBuilder;
import com.locaflix.server.service.FFmpegCommandBuilder;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StreamingDecisionService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FFmpegCommandBuilderTest {

    private final FFmpegCommandBuilder builder = new FFmpegCommandBuilder();

    @Test
    void shouldBuildLosslessVideoCopyFmp4RemuxCommandWithSeekFlags_whenRemuxingFromMidFileSegment() {
        // Given
        final TranscodeCommandSpec spec = TranscodeCommandSpecBuilder.builder()
                .ffmpegBinary("ffmpeg")
                .inputFile(Path.of("/media/dune.mkv"))
                .outputDir(Path.of("/scratch/hls/media-1"))
                .mode(TranscodeMode.REMUX)
                .quality(TranscodeQuality.ORIGINAL)
                .segmentType(StreamingDecisionService.SEGMENT_TYPE_FMP4)
                .targetAudioCodec("aac")
                .videoEncoder("copy")
                .startSegmentIndex(20)
                .segmentDurationSeconds(3.0)
                .build();

        // When
        final List<String> command = builder.buildCommand(spec);

        // Then
        assertThat(command).containsSubsequence("-ss", "60.000", "-copyts", "-start_at_zero", "-i");
        assertThat(command).containsSubsequence("-c:v", "copy");
        assertThat(command).containsSubsequence("-c:a", "aac", "-b:a", "192k", "-ac", "2");
        assertThat(command).containsSubsequence("-hls_segment_type", "fmp4");
        assertThat(command).containsSubsequence("-start_number", "20");
        assertThat(command).containsSubsequence("-hls_fmp4_init_filename", "init.mp4");
        assertThat(command).anyMatch(arg -> arg.endsWith("segment_%05d.m4s"));
    }

    @Test
    void shouldCopyAudioStreamWithoutReencode_whenRemuxTargetAudioIsCopy() {
        // Given
        final TranscodeCommandSpec spec = TranscodeCommandSpecBuilder.builder()
                .ffmpegBinary("ffmpeg")
                .inputFile(Path.of("/media/movie.mkv"))
                .outputDir(Path.of("/scratch/hls/media-2"))
                .mode(TranscodeMode.REMUX)
                .quality(TranscodeQuality.ORIGINAL)
                .segmentType(StreamingDecisionService.SEGMENT_TYPE_FMP4)
                .targetAudioCodec("copy")
                .videoEncoder("copy")
                .startSegmentIndex(0)
                .segmentDurationSeconds(3.0)
                .build();

        // When
        final List<String> command = builder.buildCommand(spec);

        // Then
        assertThat(command).doesNotContain("-ss");
        assertThat(command).containsSubsequence("-c:v", "copy");
        assertThat(command).containsSubsequence("-c:a", "copy");
    }

    @ParameterizedTest
    @CsvSource({
            "h264_nvenc, -rc, vbr",
            "h264_qsv, -preset, veryfast",
            "h264_amf, -quality, balanced",
            "h264_videotoolbox, -realtime, true",
            "libx264, -crf, 23"
    })
    void shouldEmitEncoderSpecificFlagsAndKeyframeCadence_whenBuildingTranscodeCommand(
            final String encoder,
            final String expectedFlag,
            final String expectedValue) {
        // Given
        final TranscodeCommandSpec spec = TranscodeCommandSpecBuilder.builder()
                .ffmpegBinary("ffmpeg")
                .inputFile(Path.of("/media/uhd.mkv"))
                .outputDir(Path.of("/scratch/hls/media-3"))
                .mode(TranscodeMode.TRANSCODE)
                .quality(TranscodeQuality.P720)
                .segmentType(StreamingDecisionService.SEGMENT_TYPE_MPEGTS)
                .targetAudioCodec("aac")
                .videoEncoder(encoder)
                .startSegmentIndex(0)
                .segmentDurationSeconds(3.0)
                .build();

        // When
        final List<String> command = builder.buildCommand(spec);

        // Then
        assertThat(command).containsSubsequence("-c:v", encoder);
        assertThat(command).containsSubsequence(expectedFlag, expectedValue);
        assertThat(command).containsSubsequence("-vf", "scale=-2:720");
        assertThat(command).containsSubsequence("-g", "72", "-keyint_min", "72", "-sc_threshold", "0");
        assertThat(command).containsSubsequence("-hls_segment_type", "mpegts");
        assertThat(command).anyMatch(arg -> arg.endsWith("segment_%05d.ts"));
        assertThat(command).doesNotContain("-hls_fmp4_init_filename");
    }

    @Test
    void shouldUseVaapiEncoder_whenVaapiDetected() {
        // Given
        final TranscodeCommandSpec spec = TranscodeCommandSpecBuilder.builder()
                .ffmpegBinary("ffmpeg")
                .inputFile(Path.of("/media/film.mkv"))
                .outputDir(Path.of("/scratch/hls/media-4"))
                .mode(TranscodeMode.TRANSCODE)
                .quality(TranscodeQuality.P1080)
                .segmentType(StreamingDecisionService.SEGMENT_TYPE_MPEGTS)
                .targetAudioCodec("aac")
                .videoEncoder(HardwareEncoderDetector.ENCODER_VAAPI)
                .startSegmentIndex(5)
                .segmentDurationSeconds(3.0)
                .build();

        // When
        final List<String> command = builder.buildCommand(spec);

        // Then
        assertThat(command).containsSubsequence("-ss", "15.000");
        assertThat(command).containsSubsequence("-c:v", HardwareEncoderDetector.ENCODER_VAAPI);
        assertThat(command).containsSubsequence("-start_number", "5");
    }
}
