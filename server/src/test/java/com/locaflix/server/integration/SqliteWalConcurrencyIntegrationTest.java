package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.UserRepository;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SqliteWalConcurrencyIntegrationTest {

    private static final int CONCURRENT_VIRTUAL_THREADS = 50;

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("wal-concurrency-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private PlaybackProgressRepository playbackProgressRepository;

    @Test
    void shouldHandle50ConcurrentVirtualThreadReadsAndWritesWithoutSqliteBusy_whenUsingWalMode() throws Exception {
        // Given
        final User user = userRepository.save(new User("concurrent-user", "hash", "Concurrent User", User.ROLE_USER));
        final List<MediaItem> seededItems = new ArrayList<>();
        for (int i = 0; i < CONCURRENT_VIRTUAL_THREADS; i++) {
            final MediaItem item = new MediaItem();
            item.setMediaType(MediaType.MOVIE);
            item.setTitle("Movie " + i);
            item.setFilePath("/media/concurrent/movie-" + i + ".mp4");
            item.setFileSizeBytes(1_500_000_000L);
            item.setDurationSeconds(5400.0);
            item.setBitrateBps(6_000_000L);
            seededItems.add(item);
        }
        final List<MediaItem> savedItems = mediaItemRepository.saveAllAndFlush(seededItems);

        final ClientPlatform[] platforms = ClientPlatform.values();
        final List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < CONCURRENT_VIRTUAL_THREADS; i++) {
            final int index = i;
            final MediaItem targetMedia = savedItems.get(index);
            final ClientPlatform platform = platforms[index % platforms.length];
            tasks.add(() -> {
                final boolean isVirtual = Thread.currentThread().isVirtual();
                final PlaybackProgress progress = new PlaybackProgress(
                        user, targetMedia, 120.0 + index, 5400.0, false, platform);
                playbackProgressRepository.saveAndFlush(progress);
                final List<PlaybackProgress> active = playbackProgressRepository.findContinueWatchingByUserId(user.getId());
                assertThat(active).isNotEmpty();
                return isVirtual;
            });
        }

        // When
        final List<Boolean> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            final List<Future<Boolean>> futures = executor.invokeAll(tasks);
            for (final Future<Boolean> future : futures) {
                results.add(future.get());
            }
        }

        // Then
        assertThat(results).hasSize(CONCURRENT_VIRTUAL_THREADS).allMatch(Boolean::booleanValue);
        assertThat(playbackProgressRepository.findContinueWatchingByUserId(user.getId()))
                .hasSize(CONCURRENT_VIRTUAL_THREADS);
    }
}
