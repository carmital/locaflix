package com.locaflix.server.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@FunctionalInterface
public interface TranscodeProcessLauncher {

    Process start(final List<String> command, final Path workingDir) throws IOException;

    static TranscodeProcessLauncher defaultLauncher() {
        return (command, workingDir) -> new ProcessBuilder(command)
                .directory(workingDir.toFile())
                .start();
    }
}
