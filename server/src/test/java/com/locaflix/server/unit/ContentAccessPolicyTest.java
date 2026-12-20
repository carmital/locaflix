package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.ContentAccessPolicy;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ContentAccessPolicyTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private MediaItemRepository mediaItemRepository;

    private ContentAccessPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
    }

    @Test
    void shouldAllowAdminUnrestrictedAccess_acrossAllCategoriesAndRatings() {
        // Given
        final User admin = new User("admin", "hash", "Admin", User.ROLE_ADMIN);
        final MediaItem rMovie = media(MediaType.MOVIE, "R", "Thriller");
        final MediaItem tvMaEpisode = media(MediaType.EPISODE, "TV-MA", "Drama");

        // When & Then
        assertThat(policy.canAccess(admin, rMovie)).isTrue();
        assertThat(policy.canAccess(admin, tvMaEpisode)).isTrue();
    }

    @Test
    void shouldRestrictMoviesOnlyAndTvOnlyUsers_toTheirAssignedCategories() {
        // Given
        final User moviesOnly = new User("movies-user", "hash", "Movies Only", User.ROLE_MEMBER);
        moviesOnly.setAllowedContentScopeList(List.of(User.SCOPE_MOVIES));

        final User tvOnly = new User("tv-user", "hash", "TV Only", User.ROLE_MEMBER);
        tvOnly.setAllowedContentScopeList(List.of(User.SCOPE_TV_SHOWS));

        final MediaItem movie = media(MediaType.MOVIE, "PG-13", "Sci-Fi");
        final MediaItem episode = media(MediaType.EPISODE, "TV-14", "Drama");

        // When & Then
        assertThat(policy.canAccess(moviesOnly, movie)).isTrue();
        assertThat(policy.canAccess(moviesOnly, episode)).isFalse();

        assertThat(policy.canAccess(tvOnly, episode)).isTrue();
        assertThat(policy.canAccess(tvOnly, movie)).isFalse();
    }

    @Test
    void shouldRestrictKidUsersToKidSafeRatingsAndGenresOnly() {
        // Given
        final User kid = new User("maya", "hash", "Maya", User.ROLE_KID);
        kid.setAllowedContentScopeList(List.of(User.SCOPE_KIDS));
        kid.setMaxAgeRating("PG");

        final MediaItem gMovie = media(MediaType.MOVIE, "G", "Animation");
        final MediaItem tvYEpisode = media(MediaType.EPISODE, "TV-Y7", "Kids");
        final MediaItem rMovie = media(MediaType.MOVIE, "R", "Action");
        final MediaItem tvMaEpisode = media(MediaType.EPISODE, "TV-MA", "Crime");

        // When & Then
        assertThat(policy.canAccess(kid, gMovie)).isTrue();
        assertThat(policy.canAccess(kid, tvYEpisode)).isTrue();
        assertThat(policy.canAccess(kid, rMovie)).isFalse();
        assertThat(policy.canAccess(kid, tvMaEpisode)).isFalse();
    }

    @Test
    void shouldBlockSuspendedUsersFromAllContent() {
        // Given
        final User suspended = new User("old", "hash", "Old", User.ROLE_MEMBER);
        suspended.setStatus(User.STATUS_SUSPENDED);
        final MediaItem gMovie = media(MediaType.MOVIE, "G", "Family");

        // When & Then
        assertThat(policy.canAccess(suspended, gMovie)).isFalse();
    }

    private static MediaItem media(final MediaType type, final String ageRating, final String genres) {
        final MediaItem item = new MediaItem();
        item.setMediaType(type);
        item.setAgeRating(ageRating);
        item.setGenres(genres);
        return item;
    }
}
