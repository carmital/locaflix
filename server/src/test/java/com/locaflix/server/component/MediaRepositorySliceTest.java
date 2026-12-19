package com.locaflix.server.component;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.SqliteWalConfig;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import java.nio.file.Path;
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
class MediaRepositorySliceTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("media-repo-slice.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Test
    void shouldPersistSeriesSeasonEpisodesAndResolveFollowingEpisodes_whenQueried() {
        // Given
        final Series series = seriesRepository.save(new Series("Severance"));
        final Season season1 = seasonRepository.save(new Season(series, 1, "Season 1"));
        final Season season2 = seasonRepository.save(new Season(series, 2, "Season 2"));

        final MediaItem ep1 = createEpisode("Good News About Hell", "/media/s01e01.mkv", season1, 1);
        final MediaItem ep2 = createEpisode("Half Loop", "/media/s01e02.mkv", season1, 2);
        final MediaItem s2Ep1 = createEpisode("Hello, Ms. Cobel", "/media/s02e01.mkv", season2, 1);
        mediaItemRepository.saveAll(List.of(ep1, ep2, s2Ep1));

        // When
        final List<MediaItem> afterS1E1 = mediaItemRepository.findFollowingEpisodes(series.getId(), 1, 1);
        final List<MediaItem> afterS1E2 = mediaItemRepository.findFollowingEpisodes(series.getId(), 1, 2);
        final List<MediaItem> allSeriesEpisodes = mediaItemRepository.findEpisodesBySeriesId(series.getId());

        // Then
        assertThat(afterS1E1).extracting(MediaItem::getTitle)
                .containsExactly("Half Loop", "Hello, Ms. Cobel");
        assertThat(afterS1E2).extracting(MediaItem::getTitle)
                .containsExactly("Hello, Ms. Cobel");
        assertThat(allSeriesEpisodes).hasSize(3);
    }

    @Test
    void shouldFilterBySearchAndGenreAndFetchSubtitles_whenSearchingMediaItems() {
        // Given
        final MediaItem movie = new MediaItem();
        movie.setMediaType(MediaType.MOVIE);
        movie.setTitle("Blade Runner 2049");
        movie.setFilePath("/media/blade-runner-2049.mkv");
        movie.setFileSizeBytes(12_000_000_000L);
        movie.setContainerFormat("mkv");
        movie.setVideoCodec("hevc");
        movie.setHdrFormat(HdrFormat.HDR10);
        movie.setAudioCodec("eac3");
        movie.setAudioChannels(6);
        movie.setWidth(3840);
        movie.setHeight(2160);
        movie.setResolutionBadge("4K Ultra HD");
        movie.setDurationSeconds(9800.0);
        movie.setBitrateBps(25_000_000L);
        movie.setGenreList(List.of("Sci-Fi", "Mystery"));
        movie.setFeaturedHero(true);
        movie.addSubtitleTrack(new SubtitleTrack(2, "en", "English", "subrip", true, null));

        final MediaItem saved = mediaItemRepository.saveAndFlush(movie);

        // When
        final List<MediaItem> byGenre = mediaItemRepository.searchWithDetails(null, "sci-fi");
        final List<MediaItem> bySearch = mediaItemRepository.searchWithDetails("blade", null);
        final MediaItem detailed = mediaItemRepository.findDetailedById(saved.getId()).orElseThrow();
        final List<MediaItem> heroes = mediaItemRepository.findFeaturedHeroCandidates();

        // Then
        assertThat(byGenre).hasSize(1);
        assertThat(bySearch).hasSize(1);
        assertThat(detailed.getSubtitleTracks()).hasSize(1);
        assertThat(detailed.getSubtitleTracks().getFirst().getLanguageCode()).isEqualTo("en");
        assertThat(heroes).extracting(MediaItem::getTitle).contains("Blade Runner 2049");
    }

    private static MediaItem createEpisode(
            final String title,
            final String path,
            final Season season,
            final int episodeNumber) {
        final MediaItem ep = new MediaItem();
        ep.setMediaType(MediaType.EPISODE);
        ep.setTitle(title);
        ep.setFilePath(path);
        ep.setFileSizeBytes(2_000_000_000L);
        ep.setContainerFormat("mkv");
        ep.setVideoCodec("hevc");
        ep.setHdrFormat(HdrFormat.HDR10);
        ep.setAudioCodec("eac3");
        ep.setAudioChannels(6);
        ep.setWidth(3840);
        ep.setHeight(2160);
        ep.setResolutionBadge("4K Ultra HD");
        ep.setDurationSeconds(3200.0);
        ep.setBitrateBps(12_000_000L);
        ep.setSeason(season);
        ep.setEpisodeNumber(episodeNumber);
        return ep;
    }
}
