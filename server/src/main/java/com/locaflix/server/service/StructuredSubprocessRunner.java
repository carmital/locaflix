package com.locaflix.server.service;

import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.exception.SubprocessExecutionException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.StructuredTaskScope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class StructuredSubprocessRunner {

    public SubprocessResult run(final List<String> command, final Duration timeout) {
        Objects.requireNonNull(command, "command must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (command.isEmpty()) {
            throw new IllegalArgumentException("command must not be empty");
        }

        final Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (final IOException ex) {
            throw new SubprocessExecutionException("Failed to start subprocess: " + command.getFirst(), ex);
        }

        try (var scope = StructuredTaskScope.open(
                StructuredTaskScope.Joiner.<Object>awaitAllSuccessfulOrThrow(),
                cfg -> cfg.withName("subprocess-" + command.getFirst()).withTimeout(timeout))) {

            final var stdoutTask = scope.fork(() -> readAllUtf8(process.getInputStream()));
            final var stderrTask = scope.fork(() -> readAllUtf8(process.getErrorStream()));
            final var exitCodeTask = scope.fork(() -> process.waitFor());

            scope.join();
            return new SubprocessResult(exitCodeTask.get(), stdoutTask.get(), stderrTask.get());
        } catch (final StructuredTaskScope.TimeoutException ex) {
            log.warn("Subprocess timed out after {}ms command={}", timeout.toMillis(), command.getFirst());
            throw new SubprocessExecutionException("Subprocess timed out after " + timeout.toMillis() + "ms", ex);
        } catch (final StructuredTaskScope.FailedException ex) {
            throw new SubprocessExecutionException("Subprocess failed: " + command.getFirst(), ex.getCause());
        } catch (final InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SubprocessExecutionException("Subprocess interrupted: " + command.getFirst(), ex);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private static String readAllUtf8(final InputStream inputStream) throws IOException {
        try (InputStream stream = inputStream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
