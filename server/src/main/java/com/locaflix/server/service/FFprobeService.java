package com.locaflix.server.service;

import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.SubprocessResult;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class FFprobeService implements MediaProbeGateway {

    public static final Duration DEFAULT_PROBE_TIMEOUT = Duration.ofSeconds(15);

    private final StructuredSubprocessRunner subprocessRunner;
    private final FFprobeOutputParser outputParser;
    private final BasicMediaProbeGateway fallbackProbeGateway;

    @Override
    public MediaProbeResult probe(final Path mediaFile) {
        final List<String> command = List.of(
                "ffprobe",
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                mediaFile.toAbsolutePath().normalize().toString());
        try {
            final SubprocessResult result = subprocessRunner.run(command, DEFAULT_PROBE_TIMEOUT);
            if (!result.isSuccess() || result.stdout().isBlank()) {
                log.debug("ffprobe exited with code={} for file={}, using fallback metadata",
                        result.exitCode(), mediaFile.getFileName());
                return fallbackProbeGateway.probe(mediaFile);
            }
            return outputParser.parse(result.stdout(), mediaFile);
        } catch (final RuntimeException ex) {
            log.debug("ffprobe unavailable or failed for file={}: {}, using fallback metadata",
                    mediaFile.getFileName(), ex.getMessage());
            return fallbackProbeGateway.probe(mediaFile);
        }
    }
}
