package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.exception.SubprocessExecutionException;
import com.locaflix.server.service.FFprobeService;
import com.locaflix.server.service.StructuredSubprocessRunner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class FFprobeSubprocessIntegrationTest {

    @Autowired
    private StructuredSubprocessRunner subprocessRunner;

    @Autowired
    private FFprobeService ffprobeService;

    @TempDir
    Path tempDir;

    @Test
    void shouldDrainStdoutAndStderrConcurrently_whenRunningRealSubprocessInStructuredTaskScope() {
        // Given
        final String javaBinary = Path.of(System.getProperty("java.home"), "bin", "java").toString();

        // When
        final SubprocessResult result = subprocessRunner.run(List.of(javaBinary, "-version"), Duration.ofSeconds(10));

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.stdout() + result.stderr()).contains("25");
    }

    @Test
    void shouldCancelAndDestroySubprocess_whenTimeoutExpiresInStructuredTaskScope() {
        // Given
        final boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        final List<String> sleepCommand = isWindows
                ? List.of("powershell", "-NoProfile", "-Command", "Start-Sleep -Seconds 15")
                : List.of("sleep", "15");

        // When / Then
        assertThatThrownBy(() -> subprocessRunner.run(sleepCommand, Duration.ofMillis(400)))
                .isInstanceOf(SubprocessExecutionException.class)
                .hasMessageContaining("timed out");
    }

    @Test
    void shouldFallbackToFilenameInference_whenProbingSyntheticNonVideoFile() throws Exception {
        // Given
        final Path fakeFile = Files.write(tempDir.resolve("TestMovie.2024.1080p.mp4"), new byte[128]);

        // When
        final MediaProbeResult result = ffprobeService.probe(fakeFile);

        // Then
        assertThat(result.containerFormat()).isEqualTo("mp4");
        assertThat(result.resolutionBadge()).isEqualTo("1080p");
    }
}
