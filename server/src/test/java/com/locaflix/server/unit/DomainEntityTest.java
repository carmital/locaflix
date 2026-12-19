package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.DevicePairingCode;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.PairingStatus;
import com.locaflix.server.domain.PlaybackProgress;
import com.locaflix.server.domain.Season;
import com.locaflix.server.domain.Series;
import com.locaflix.server.domain.SubtitleTrack;
import com.locaflix.server.domain.User;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainEntityTest {

    @Test
    void shouldDeriveResolutionBadge_whenGivenVideoDimensions() {
        // Given / When / Then
        assertThat(MediaItem.deriveResolutionBadge(3840, 2160)).isEqualTo("4K Ultra HD");
        assertThat(MediaItem.deriveResolutionBadge(1920, 1080)).isEqualTo("1080p");
        assertThat(MediaItem.deriveResolutionBadge(1280, 720)).isEqualTo("720p");
        assertThat(MediaItem.deriveResolutionBadge(854, 480)).isEqualTo("SD");
    }

    @Test
    void shouldNormalizeGenres_whenSettingAndReadingGenreList() {
        // Given
        final MediaItem item = new MediaItem();

        // When
        item.setGenreList(List.of(" Sci-Fi ", "Thriller", "Sci-Fi", " "));

        // Then
        assertThat(item.getGenres()).isEqualTo("Sci-Fi, Thriller");
        assertThat(item.getGenreList()).containsExactly("Sci-Fi", "Thriller");
    }

    @Test
    void shouldTransitionPairingCodeToApproved_whenApprovedByUser() {
        // Given
        final Instant expiresAt = Instant.parse("2026-12-19T12:05:00Z");
        final DevicePairingCode code = new DevicePairingCode(
                "device-secret-123",
                "842-910",
                ClientPlatform.APPLE_TV,
                "Living Room Apple TV",
                expiresAt);
        final User user = new User("tal", "$2a$10$hash", "Tal", User.ROLE_ADMIN);

        // When
        code.approveBy(user);

        // Then
        assertThat(code.getStatus()).isEqualTo(PairingStatus.APPROVED);
        assertThat(code.getApprovedByUser()).isSameAs(user);
        assertThat(code.isExpiredAt(Instant.parse("2026-12-19T12:04:59Z"))).isFalse();
        assertThat(code.isExpiredAt(expiresAt)).isTrue();
    }

    @Test
    void shouldRejectInvalidEntityInvariants_whenConstructingEntities() {
        // Given
        final Series series = new Series("Severance");
        final User user = new User("tal", "hash", "Tal", User.ROLE_USER);
        final MediaItem item = new MediaItem();

        // When / Then
        assertThatThrownBy(() -> new Season(series, -1, "Invalid"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SubtitleTrack(-1, "en", "English", "webvtt", true, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlaybackProgress(user, item, -5.0, 100.0, false, ClientPlatform.WEB))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
