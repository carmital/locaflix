package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.MediaItemDto;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.PlaybackProgressDto;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CrossDevicePlaybackIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("cross-device-playback.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private SeasonRepository seasonRepository;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void shouldSyncResumeAcrossAppleTvIosAndAndroidTvAndAutoPromoteNextEpisode_whenEpisodeCompleted() {
        // Given
        final User user = userRepository.save(new User("family-user", "hash", "Family User", User.ROLE_USER));
        final Series series = seriesRepository.save(new Series("Severance"));
        final Season season1 = seasonRepository.save(new Season(series, 1, "Season 1"));

        final MediaItem ep1 = mediaItemRepository.save(createHevcMkvEpisode("Good News About Hell", "/media/s01e01.mkv", season1, 1));
        final MediaItem ep2 = mediaItemRepository.save(createHevcMkvEpisode("Half Loop", "/media/s01e02.mkv", season1, 2));

        final String bearerToken = "Bearer " + jwtTokenProvider.generateAccessToken(user);
        final RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader(HttpHeaders.AUTHORIZATION, bearerToken)
                .build();

        // When 1: Pause Episode 1 at 40% on Apple TV
        final PlaybackProgressDto midProgress = client.post()
                .uri("/api/v1/playback/progress")
                .header(LocaflixHeaders.HEADER_USER_ID, String.valueOf(user.getId()))
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "APPLE_TV")
                .body(new PlaybackHeartbeatRequest(ep1.getId(), 1200.0, 3000.0))
                .retrieve()
                .body(PlaybackProgressDto.class);

        // Query Continue Watching from iOS
        final List<MediaItemDto> iosContinue = client.get()
                .uri("/api/v1/playback/continue-watching")
                .header(LocaflixHeaders.HEADER_USER_ID, String.valueOf(user.getId()))
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "IOS")
                .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        // When 2: Finish Episode 1 at 95% on iOS -> auto-promotes Episode 2
        final PlaybackProgressDto finishProgress = client.post()
                .uri("/api/v1/playback/progress")
                .header(LocaflixHeaders.HEADER_USER_ID, String.valueOf(user.getId()))
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "IOS")
                .body(new PlaybackHeartbeatRequest(ep1.getId(), 2850.0, 3000.0))
                .retrieve()
                .body(PlaybackProgressDto.class);

        // Query Continue Watching from Android TV -> should show Episode 2 ready for DIRECT_PLAY!
        final List<MediaItemDto> androidTvContinue = client.get()
                .uri("/api/v1/playback/continue-watching")
                .header(LocaflixHeaders.HEADER_USER_ID, String.valueOf(user.getId()))
                .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "ANDROID_TV")
                .header(LocaflixHeaders.HEADER_NETWORK_MODE, "LAN")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        // Then
        assertThat(midProgress).isNotNull();
        assertThat(midProgress.completed()).isFalse();
        assertThat(midProgress.progressPercent()).isEqualTo(40.0);

        assertThat(iosContinue).hasSize(1);
        assertThat(iosContinue.getFirst().id()).isEqualTo(ep1.getId());
        assertThat(iosContinue.getFirst().resumePositionSeconds()).isEqualTo(1200.0);
        assertThat(iosContinue.getFirst().lastClientPlatform()).isEqualTo(ClientPlatform.APPLE_TV);
        assertThat(iosContinue.getFirst().streamingMode()).isEqualTo(StreamingMode.DIRECT_STREAM_REMUX);

        assertThat(finishProgress).isNotNull();
        assertThat(finishProgress.completed()).isTrue();
        assertThat(finishProgress.nextEpisodeMediaId()).isEqualTo(ep2.getId());

        assertThat(androidTvContinue).hasSize(1);
        assertThat(androidTvContinue.getFirst().id()).isEqualTo(ep2.getId());
        assertThat(androidTvContinue.getFirst().title()).isEqualTo("Half Loop");
        assertThat(androidTvContinue.getFirst().streamingMode()).isEqualTo(StreamingMode.DIRECT_PLAY);
    }

    private static MediaItem createHevcMkvEpisode(
            final String title,
            final String path,
            final Season season,
            final int episodeNumber) {
        final MediaItem ep = new MediaItem();
        ep.setMediaType(MediaType.EPISODE);
        ep.setTitle(title);
        ep.setFilePath(path);
        ep.setFileSizeBytes(4_000_000_000L);
        ep.setContainerFormat("mkv");
        ep.setVideoCodec("hevc");
        ep.setHdrFormat(HdrFormat.HDR10);
        ep.setAudioCodec("truehd");
        ep.setAudioChannels(8);
        ep.setWidth(3840);
        ep.setHeight(2160);
        ep.setResolutionBadge("4K Ultra HD");
        ep.setDurationSeconds(3000.0);
        ep.setBitrateBps(18_000_000L);
        ep.setSeason(season);
        ep.setEpisodeNumber(episodeNumber);
        return ep;
    }
}
