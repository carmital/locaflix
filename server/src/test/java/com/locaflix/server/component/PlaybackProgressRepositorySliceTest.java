package com.locaflix.server.component;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.SqliteWalConfig;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.DevicePairingCode;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.DevicePairingCodeRepository;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.PlaybackProgressRepository;
import com.locaflix.server.repository.UserRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(SqliteWalConfig.class)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PlaybackProgressRepositorySliceTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("playback-repo-slice.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private PlaybackProgressRepository playbackProgressRepository;

    @Autowired
    private DevicePairingCodeRepository devicePairingCodeRepository;

    @Test
    void shouldOrderUnfinishedItemsByMostRecent_whenQueryingContinueWatching() {
        // Given
        final User user = userRepository.save(new User("tal", "hash", "Tal", User.ROLE_ADMIN));
        final MediaItem older = mediaItemRepository.save(createMovie("Arrival", "/media/arrival.mp4"));
        final MediaItem newer = mediaItemRepository.save(createMovie("Dune", "/media/dune.mp4"));
        final MediaItem finished = mediaItemRepository.save(createMovie("Interstellar", "/media/interstellar.mp4"));

        final PlaybackProgress pOlder = new PlaybackProgress(user, older, 600.0, 6900.0, false, ClientPlatform.WEB);
        pOlder.setUpdatedAt(Instant.parse("2026-12-19T10:00:00Z"));
        final PlaybackProgress pNewer = new PlaybackProgress(user, newer, 1800.0, 9300.0, false, ClientPlatform.APPLE_TV);
        pNewer.setUpdatedAt(Instant.parse("2026-12-19T11:30:00Z"));
        final PlaybackProgress pFinished = new PlaybackProgress(user, finished, 9900.0, 10140.0, true, ClientPlatform.ANDROID_TV);
        pFinished.setUpdatedAt(Instant.parse("2026-12-19T12:00:00Z"));

        playbackProgressRepository.saveAllAndFlush(List.of(pOlder, pNewer, pFinished));

        // When
        final List<PlaybackProgress> continueWatching = playbackProgressRepository.findContinueWatchingByUserId(user.getId());

        // Then
        assertThat(continueWatching).hasSize(2);
        assertThat(continueWatching.get(0).getMediaItem().getTitle()).isEqualTo("Dune");
        assertThat(continueWatching.get(0).getLastClientPlatform()).isEqualTo(ClientPlatform.APPLE_TV);
        assertThat(continueWatching.get(1).getMediaItem().getTitle()).isEqualTo("Arrival");
    }

    @Test
    void shouldLookupAndPruneExpiredPairingCodes_whenRepositoryQueried() {
        // Given
        final Instant now = Instant.parse("2026-12-19T12:00:00Z");
        final DevicePairingCode expired = new DevicePairingCode(
                "dev-expired", "111-222", ClientPlatform.ANDROID_TV, "Old TV", now.minusSeconds(60));
        final DevicePairingCode active = new DevicePairingCode(
                "dev-active", "842-910", ClientPlatform.APPLE_TV, "Living Room Apple TV", now.plusSeconds(300));
        devicePairingCodeRepository.saveAllAndFlush(List.of(expired, active));

        // When
        final long deleted = devicePairingCodeRepository.deleteByExpiresAtBefore(now);

        // Then
        assertThat(deleted).isEqualTo(1L);
        assertThat(devicePairingCodeRepository.findByUserCode("842-910")).isPresent();
        assertThat(devicePairingCodeRepository.findByDeviceCode("dev-expired")).isEmpty();
    }

    private static MediaItem createMovie(final String title, final String path) {
        final MediaItem item = new MediaItem();
        item.setMediaType(MediaType.MOVIE);
        item.setTitle(title);
        item.setFilePath(path);
        item.setFileSizeBytes(1_000_000_000L);
        item.setDurationSeconds(7200.0);
        item.setBitrateBps(8_000_000L);
        return item;
    }
}
