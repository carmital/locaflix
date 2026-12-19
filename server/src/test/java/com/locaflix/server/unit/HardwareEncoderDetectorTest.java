package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StructuredSubprocessRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HardwareEncoderDetectorTest {

    private final HardwareEncoderDetector detector =
            new HardwareEncoderDetector(mock(StructuredSubprocessRunner.class));

    @ParameterizedTest
    @CsvSource({
            "'V..... h264_nvenc NVIDIA NVENC H.264 encoder', h264_nvenc",
            "'V..... h264_qsv H.264 Intel Quick Sync Video', h264_qsv",
            "'V..... h264_amf AMD AMF H.264 Encoder', h264_amf",
            "'V..... h264_videotoolbox VideoToolbox H.264 Encoder', h264_videotoolbox",
            "'V..... h264_vaapi H.264/AVC (VAAPI)', h264_vaapi",
            "'V..... libx264 H.264 / AVC / MPEG-4 AVC', libx264"
    })
    void shouldSelectMatchingHardwareEncoder_whenPresentInFfmpegOutput(
            final String encoderOutput,
            final String expectedEncoder) {
        // Given / When
        final String selected = detector.selectPreferredEncoder(encoderOutput);

        // Then
        assertThat(selected).isEqualTo(expectedEncoder);
    }

    @Test
    void shouldRespectPriorityOrderAndFallbackToLibx264_whenMultipleOrNoEncodersPresent() {
        // Given
        final String multi = "V..... h264_vaapi\nV..... h264_nvenc\nV..... libx264";

        // When / Then
        assertThat(detector.selectPreferredEncoder(multi)).isEqualTo(HardwareEncoderDetector.ENCODER_NVENC);
        assertThat(detector.selectPreferredEncoder("")).isEqualTo(HardwareEncoderDetector.ENCODER_SOFTWARE_FALLBACK);
        assertThat(detector.selectPreferredEncoder(null)).isEqualTo(HardwareEncoderDetector.ENCODER_SOFTWARE_FALLBACK);
    }
}
