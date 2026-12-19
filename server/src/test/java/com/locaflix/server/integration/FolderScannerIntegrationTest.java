package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Series;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import com.locaflix.server.service.FolderScannerService;
import com.locaflix.server.service.LibraryWatchService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
class FolderScannerIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("scanner-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private FolderScannerService folderScannerService;

    @Autowired
    private LibraryWatchService libraryWatchService;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Test
    void shouldIndexMoviesSeriesNfoArtworkAndSubtitles_whenScanningMediaDirectories() throws Exception {
        // Given
        final Path moviesRoot = Files.createDirectories(tempDir.resolve("media/movies/Inception (2010)"));
        final Path movieFile = Files.write(moviesRoot.resolve("Inception (2010) [1080p].mp4"), new byte[1024]);
        Files.writeString(moviesRoot.resolve("Inception (2010) [1080p].nfo"), """
                <movie>
                  <title>Inception</title>
                  <plot>Mind-bending heist thriller.</plot>
                  <year>2010</year>
                  <mpaa>PG-13</mpaa>
                  <genre>Sci-Fi</genre>
                  <genre>Thriller</genre>
                </movie>
                """);
        Files.writeString(moviesRoot.resolve("Inception (2010) [1080p].en.srt"), "1\n00:00:01,000 --> 00:00:03,000\nHello\n");
        Files.write(moviesRoot.resolve("poster.jpg"), new byte[32]);

        final Path seriesRoot = Files.createDirectories(tempDir.resolve("media/series/Severance/Season 01"));
        Files.writeString(seriesRoot.getParent().resolve("tvshow.nfo"), """
                <tvshow>
                  <title>Severance</title>
                  <plot>Work-life balance taken to the extreme.</plot>
                  <year>2022</year>
                </tvshow>
                """);
        Files.write(seriesRoot.getParent().resolve("backdrop.jpg"), new byte[32]);
        Files.write(seriesRoot.resolve("Severance.S01E01.Good.News.About.Hell.2160p.HEVC.HDR10.mkv"), new byte[2048]);
        Files.write(seriesRoot.resolve("Severance.S01E02.Half.Loop.2160p.HEVC.HDR10.mkv"), new byte[2048]);

        // When
        final int indexedCount = folderScannerService.scanDirectories(List.of(tempDir.resolve("media")));
        final int rescanCount = folderScannerService.scanDirectories(List.of(tempDir.resolve("media")));

        // Then
        assertThat(indexedCount).isEqualTo(3);
        assertThat(rescanCount).isEqualTo(3);

        final List<MediaItem> movies = mediaItemRepository.findByMediaTypeWithDetails(MediaType.MOVIE);
        assertThat(movies).hasSize(1);
        final MediaItem movie = movies.getFirst();
        assertThat(movie.getTitle()).isEqualTo("Inception");
        assertThat(movie.getOverview()).isEqualTo("Mind-bending heist thriller.");
        assertThat(movie.getReleaseYear()).isEqualTo(2010);
        assertThat(movie.getAgeRating()).isEqualTo("PG-13");
        assertThat(movie.getGenreList()).containsExactly("Sci-Fi", "Thriller");
        assertThat(movie.getPosterUrl()).endsWith("poster.jpg");
        assertThat(movie.getSubtitleTracks()).hasSize(1);
        assertThat(movie.getSubtitleTracks().getFirst().getLanguageCode()).isEqualTo("en");

        final Series series = seriesRepository.findByTitleIgnoreCase("Severance").orElseThrow();
        assertThat(series.getOverview()).isEqualTo("Work-life balance taken to the extreme.");
        assertThat(series.getBackdropUrl()).endsWith("backdrop.jpg");
        assertThat(seasonRepository.findBySeriesIdOrderBySeasonNumberAsc(series.getId())).hasSize(1);

        final List<MediaItem> episodes = mediaItemRepository.findEpisodesBySeriesId(series.getId());
        assertThat(episodes).hasSize(2);
        assertThat(episodes.getFirst().getHdrFormat()).isEqualTo(HdrFormat.HDR10);
        assertThat(episodes.getFirst().getResolutionBadge()).isEqualTo("4K Ultra HD");

        // Path traversal guard check
        final boolean outsideAllowed = folderScannerService.scanSingleFile(seriesRoot, movieFile);
        assertThat(outsideAllowed).isFalse();
    }

    @Test
    void shouldStartAndStopWatchServiceOnVirtualThread_whenWatchingTempDirectory() throws Exception {
        // Given
        final Path watchDir = Files.createDirectories(tempDir.resolve("watched-media"));

        // When
        libraryWatchService.startWatching(List.of(watchDir));
        final boolean runningBeforeStop = libraryWatchService.isRunning();
        libraryWatchService.stopWatching();

        // Then
        assertThat(runningBeforeStop).isTrue();
        assertThat(libraryWatchService.isRunning()).isFalse();
    }
}
