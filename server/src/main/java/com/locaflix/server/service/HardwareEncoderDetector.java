package com.locaflix.server.service;

import com.locaflix.server.dto.SubprocessResult;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class HardwareEncoderDetector {

    public static final String ENCODER_NVENC = "h264_nvenc";
    public static final String ENCODER_QSV = "h264_qsv";
    public static final String ENCODER_AMF = "h264_amf";
    public static final String ENCODER_VIDEOTOOLBOX = "h264_videotoolbox";
    public static final String ENCODER_VAAPI = "h264_vaapi";
    public static final String ENCODER_SOFTWARE_FALLBACK = "libx264";

    private static final List<String> PREFERRED_HW_ENCODERS = List.of(
            ENCODER_NVENC,
            ENCODER_QSV,
            ENCODER_AMF,
            ENCODER_VIDEOTOOLBOX,
            ENCODER_VAAPI);
    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(5);

    private final StructuredSubprocessRunner subprocessRunner;
    private final AtomicReference<String> cachedEncoder = new AtomicReference<>();

    public String detectBestH264Encoder() {
        final String cached = cachedEncoder.get();
        if (cached != null) {
            return cached;
        }
        final String detected = probeEncoders();
        cachedEncoder.compareAndSet(null, detected);
        return cachedEncoder.get();
    }

    public String selectPreferredEncoder(final String ffmpegEncodersOutput) {
        if (ffmpegEncodersOutput == null || ffmpegEncodersOutput.isBlank()) {
            return ENCODER_SOFTWARE_FALLBACK;
        }
        for (final String encoder : PREFERRED_HW_ENCODERS) {
            if (ffmpegEncodersOutput.contains(encoder)) {
                return encoder;
            }
        }
        return ENCODER_SOFTWARE_FALLBACK;
    }

    private String probeEncoders() {
        try {
            final SubprocessResult result = subprocessRunner.run(
                    List.of("ffmpeg", "-hide_banner", "-encoders"),
                    PROBE_TIMEOUT);
            if (!result.isSuccess()) {
                return ENCODER_SOFTWARE_FALLBACK;
            }
            final String selected = selectPreferredEncoder(result.stdout());
            log.info("Detected preferred H.264 encoder={}", selected);
            return selected;
        } catch (final RuntimeException ex) {
            log.debug("FFmpeg encoder detection unavailable ({}), defaulting to {}",
                    ex.getMessage(), ENCODER_SOFTWARE_FALLBACK);
            return ENCODER_SOFTWARE_FALLBACK;
        }
    }
}
