package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryWatchService {

    private final LocaflixMediaProperties mediaProperties;
    private final FolderScannerService folderScannerService;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Map<WatchKey, WatchedDirectory> watchedDirectories = new ConcurrentHashMap<>();
    private volatile WatchService watchService;
    private volatile Thread watcherThread;

    @PostConstruct
    void startIfEnabled() {
        if (!mediaProperties.watchEnabled()) {
            log.debug("Library WatchService disabled by configuration");
            return;
        }
        final List<Path> roots = mediaProperties.libraryPaths().stream()
                .filter(path -> path != null && !path.isBlank())
                .map(path -> Path.of(path).toAbsolutePath().normalize())
                .filter(Files::isDirectory)
                .toList();
        startWatching(roots);
    }

    public void startWatching(final List<Path> libraryRoots) {
        if (libraryRoots.isEmpty()) {
            return;
        }
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            final WatchService ws = FileSystems.getDefault().newWatchService();
            this.watchService = ws;
            for (final Path root : libraryRoots) {
                registerTree(ws, root.toAbsolutePath().normalize(), root.toAbsolutePath().normalize());
            }
            this.watcherThread = Thread.ofVirtual()
                    .name("locaflix-library-watcher")
                    .start(() -> watchLoop(ws));
            log.info("Started LibraryWatchService on Virtual Thread monitoring {} directories", watchedDirectories.size());
        } catch (final IOException ex) {
            running.set(false);
            log.warn("Failed to start LibraryWatchService: {}", ex.getMessage());
        }
    }

    @PreDestroy
    public void stopWatching() {
        running.set(false);
        final WatchService ws = this.watchService;
        if (ws != null) {
            try {
                ws.close();
            } catch (final IOException ex) {
                log.debug("Error closing WatchService: {}", ex.getMessage());
            }
        }
        watchedDirectories.clear();
        final Thread thread = this.watcherThread;
        if (thread != null) {
            thread.interrupt();
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    private void registerTree(final WatchService ws, final Path root, final Path startDir) throws IOException {
        try (Stream<Path> walk = Files.walk(startDir)) {
            final List<Path> dirs = walk.filter(Files::isDirectory).toList();
            for (final Path dir : dirs) {
                final WatchKey key = dir.register(
                        ws,
                        StandardWatchEventKinds.ENTRY_CREATE,
                        StandardWatchEventKinds.ENTRY_MODIFY);
                watchedDirectories.put(key, new WatchedDirectory(root, dir));
            }
        }
    }

    private void watchLoop(final WatchService ws) {
        while (running.get()) {
            final WatchKey key;
            try {
                key = ws.take();
            } catch (final ClosedWatchServiceException | InterruptedException _) {
                Thread.currentThread().interrupt();
                break;
            }

            final WatchedDirectory watched = watchedDirectories.get(key);
            if (watched != null) {
                for (final WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                        continue;
                    }
                    final Path relative = (Path) event.context();
                    final Path resolved = watched.directory().resolve(relative).toAbsolutePath().normalize();
                    if (Files.isDirectory(resolved) && event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                        try {
                            registerTree(ws, watched.root(), resolved);
                        } catch (final IOException ex) {
                            log.debug("Failed to watch new subdirectory {}: {}", resolved, ex.getMessage());
                        }
                    } else if (Files.isRegularFile(resolved)) {
                        folderScannerService.scanSingleFile(watched.root(), resolved);
                    }
                }
            }
            if (!key.reset()) {
                watchedDirectories.remove(key);
            }
        }
    }

    private record WatchedDirectory(Path root, Path directory) {}
}
