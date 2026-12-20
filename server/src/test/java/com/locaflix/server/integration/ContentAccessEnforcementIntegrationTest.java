package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.AdminUserDto;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.CatalogSectionsResponse;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.PlaybackHeartbeatRequest;
import com.locaflix.server.dto.StreamTokenRequest;
import com.locaflix.server.dto.UpdateUserAccessRequest;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.SeasonRepository;
import com.locaflix.server.repository.SeriesRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.LoginRateLimitFilter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ContentAccessEnforcementIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("content-rbac-integration.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private MediaItemRepository mediaItemRepository;
    @Autowired
    private SeriesRepository seriesRepository;
    @Autowired
    private SeasonRepository seasonRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private LoginRateLimitFilter loginRateLimitFilter;

    @BeforeEach
    void resetRateLimits() {
        loginRateLimitFilter.reset();
    }

    @Test
    void shouldEnforceMoviesTvKidsAndAdminPermissionsAcrossCatalogStreamsAndHeartbeats() throws Exception {
        // Given: 3 distinct items — R-rated Movie, TV-MA Series Episode, and G-rated Kids Movie
        final Path f1 = Files.write(tempDir.resolve("action-r.mp4"), new byte[1024]);
        final Path f2 = Files.write(tempDir.resolve("drama-ep.mp4"), new byte[1024]);
        final Path f3 = Files.write(tempDir.resolve("kids-g.mp4"), new byte[1024]);

        final MediaItem rMovie = saveItem("Die Hard", MediaType.MOVIE, "R", "Action", f1, null);
        final Series dramaSeries = seriesRepository.save(new Series("Dark Drama"));
        final Season season1 = seasonRepository.save(new Season(dramaSeries, 1, "Season 1"));
        final MediaItem tvEpisode = saveItem("Episode 1", MediaType.EPISODE, "TV-MA", "Drama", f2, season1);
        final MediaItem kidsMovie = saveItem("Toy Story", MediaType.MOVIE, "G", "Kids,Animation", f3, null);

        final User moviesOnlyUser = new User("moviesonly", passwordEncoder.encode("pass12345"), "Movies Only", User.ROLE_MEMBER);
        moviesOnlyUser.setAllowedContentScopeList(List.of(User.SCOPE_MOVIES));
        final User savedMoviesUser = userRepository.save(moviesOnlyUser);

        final User kidUser = new User("kiduser", passwordEncoder.encode("pass12345"), "Kid User", User.ROLE_KID);
        kidUser.setAllowedContentScopeList(List.of(User.SCOPE_KIDS));
        kidUser.setMaxAgeRating("PG");
        userRepository.save(kidUser);

        final RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        final AuthTokenResponse adminAuth = login(client, "admin", "test-admin-password");
        final AuthTokenResponse moviesAuth = login(client, "moviesonly", "pass12345");
        final AuthTokenResponse kidAuth = login(client, "kiduser", "pass12345");

        // 1. Movies-only user sees movies in catalog, NOT TV episode
        final CatalogSectionsResponse moviesCatalog = client.get()
                .uri("/api/v1/library/sections")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken())
                .retrieve()
                .body(CatalogSectionsResponse.class);
        assertThat(moviesCatalog).isNotNull();
        final List<Long> moviesVisibleIds = moviesCatalog.rows().stream()
                .flatMap(r -> r.items().stream())
                .map(i -> i.id())
                .distinct()
                .toList();
        assertThat(moviesVisibleIds).contains(rMovie.getId(), kidsMovie.getId());
        assertThat(moviesVisibleIds).doesNotContain(tvEpisode.getId());

        // 2. Direct unauthorized access to TV episode detail, series, stream-token, direct stream, HLS & heartbeat -> 403 Forbidden
        assertStatus(client.get().uri("/api/v1/media/{id}", tvEpisode.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken()), HttpStatus.FORBIDDEN);
        assertStatus(client.get().uri("/api/v1/series/{id}", dramaSeries.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken()), HttpStatus.FORBIDDEN);
        assertStatus(client.post().uri("/api/v1/auth/stream-token")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken())
                .body(new StreamTokenRequest(tvEpisode.getId())), HttpStatus.FORBIDDEN);
        assertStatus(client.get().uri("/api/v1/media/{id}/stream", tvEpisode.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken()), HttpStatus.FORBIDDEN);
        assertStatus(client.get().uri("/api/v1/media/{id}/hls/master.m3u8", tvEpisode.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken()), HttpStatus.FORBIDDEN);
        assertStatus(client.post().uri("/api/v1/playback/progress")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken())
                .body(new PlaybackHeartbeatRequest(tvEpisode.getId(), 120.0, 1800.0)), HttpStatus.FORBIDDEN);

        // 3. Kid user sees ONLY G-rated kidsMovie, blocked from R movie and TV-MA episode
        final CatalogSectionsResponse kidCatalog = client.get()
                .uri("/api/v1/library/sections")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + kidAuth.accessToken())
                .retrieve()
                .body(CatalogSectionsResponse.class);
        assertThat(kidCatalog).isNotNull();
        final List<Long> kidVisibleIds = kidCatalog.rows().stream()
                .flatMap(r -> r.items().stream())
                .map(i -> i.id())
                .distinct()
                .toList();
        assertThat(kidVisibleIds).containsExactly(kidsMovie.getId());
        assertStatus(client.get().uri("/api/v1/media/{id}", rMovie.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + kidAuth.accessToken()), HttpStatus.FORBIDDEN);

        // 4. Admin grants TV_SHOWS to moviesonly user -> now episode detail returns 200 OK!
        final AdminUserDto updatedUser = client.put()
                .uri("/api/v1/admin/users/{id}/access", savedMoviesUser.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAuth.accessToken())
                .body(new UpdateUserAccessRequest("MEMBER", List.of("MOVIES", "TV_SHOWS"), "ALL"))
                .retrieve()
                .body(AdminUserDto.class);
        assertThat(updatedUser).isNotNull();
        assertThat(updatedUser.allowedContentScopes()).containsExactlyInAnyOrder("MOVIES", "TV_SHOWS");

        assertStatus(client.get().uri("/api/v1/media/{id}", tvEpisode.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + moviesAuth.accessToken()), HttpStatus.OK);

        // 5. Admin suspends moviesonly user -> login rejected (401 Unauthorized)
        client.post()
                .uri("/api/v1/admin/users/{id}/suspend", savedMoviesUser.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAuth.accessToken())
                .retrieve()
                .toBodilessEntity();
        assertStatus(client.post().uri("/api/v1/auth/login")
                .body(new LoginRequest("moviesonly", "pass12345")), HttpStatus.UNAUTHORIZED);
    }

    private MediaItem saveItem(
            final String title,
            final MediaType type,
            final String rating,
            final String genres,
            final Path path,
            final Season season) {
        final MediaItem item = new MediaItem();
        item.setTitle(title);
        item.setMediaType(type);
        item.setAgeRating(rating);
        item.setGenres(genres);
        item.setFilePath(path.toAbsolutePath().normalize().toString());
        item.setFileSizeBytes(1024L);
        item.setContainerFormat("mp4");
        item.setVideoCodec("h264");
        item.setAudioCodec("aac");
        item.setDurationSeconds(1800.0);
        if (season != null) {
            item.setSeason(season);
            item.setEpisodeNumber(1);
        }
        return mediaItemRepository.saveAndFlush(item);
    }

    private static AuthTokenResponse login(final RestClient client, final String username, final String password) {
        final AuthTokenResponse res = client.post()
                .uri("/api/v1/auth/login")
                .body(new LoginRequest(username, password))
                .retrieve()
                .body(AuthTokenResponse.class);
        assertThat(res).isNotNull();
        return res;
    }

    private static void assertStatus(final RestClient.RequestHeadersSpec<?> spec, final HttpStatus expected) {
        final ResponseEntity<String> res = spec.exchange(
                (req, resp) -> ResponseEntity.status(resp.getStatusCode()).body(resp.bodyTo(String.class)));
        assertThat(res.getStatusCode()).isEqualTo(expected);
    }
}
