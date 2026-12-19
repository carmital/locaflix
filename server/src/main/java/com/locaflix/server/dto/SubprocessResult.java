package com.locaflix.server.dto;

import java.util.Objects;

public record SubprocessResult(
        int exitCode,
        String stdout,
        String stderr
) {
    public SubprocessResult {
        Objects.requireNonNull(stdout, "stdout must not be null");
        Objects.requireNonNull(stderr, "stderr must not be null");
    }

    public boolean isSuccess() {
        return exitCode == 0;
    }
}
