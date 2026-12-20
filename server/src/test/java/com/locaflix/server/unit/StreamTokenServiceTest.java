package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.StreamTokenService;
import com.locaflix.server.security.StreamTokenValidationResult;
import com.locaflix.server.service.ContentAccessPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StreamTokenServiceTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-19T12:00:00Z");

    @Mock
    private MediaItemRepository mediaItemRepository;

    @Mock
    private UserRepository userRepository;

    private static LocaflixSecurityProperties properties() {
        return new LocaflixSecurityProperties(
                "stream-token-test-secret-key-at-least-32-bytes",
                3600L, 604800L, 14400L, 5, 60L,
                "admin", "pass", "Admin", "http://localhost:8080", "", List.of(), List.of());
    }

    @Test
    void shouldIssueAndValidateMediaScopedStreamToken_whenSignatureAndMediaIdMatch() {
        // Given
        final MediaItem item = new MediaItem();
        item.setId(42L);
        item.setMediaType(MediaType.MOVIE);
        when(mediaItemRepository.findById(42L)).thenReturn(Optional.of(item));
        when(userRepository.findById(7L)).thenReturn(Optional.empty());
        final ContentAccessPolicy policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
        final StreamTokenService service = new StreamTokenService(
                properties(), mediaItemRepository, policy, Clock.fixed(BASE_TIME, ZoneOffset.UTC));

        // When
        final StreamTokenResponse issued = service.issueStreamToken(7L, 42L);
        final StreamTokenValidationResult validation = service.validate(issued.streamToken(), 42L);

        // Then
        assertThat(issued.expiresAt()).isEqualTo(BASE_TIME.plusSeconds(14400L));
        assertThat(validation).isInstanceOf(StreamTokenValidationResult.Valid.class);
        final var valid = (StreamTokenValidationResult.Valid) validation;
        assertThat(valid.userId()).isEqualTo(7L);
        assertThat(valid.mediaId()).isEqualTo(42L);
    }

    @Test
    void shouldRejectExpiredCrossMediaAndTamperedTokens_whenValidatingStreamToken() {
        // Given
        final LocaflixSecurityProperties props = properties();
        final ContentAccessPolicy policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
        final StreamTokenService issuer = new StreamTokenService(
                props, mediaItemRepository, policy, Clock.fixed(BASE_TIME, ZoneOffset.UTC));
        final StreamTokenService expiredVerifier = new StreamTokenService(
                props, mediaItemRepository, policy, Clock.fixed(BASE_TIME.plusSeconds(14401L), ZoneOffset.UTC));

        final StreamTokenResponse issued = issuer.createSignedToken(7L, 42L);
        final String token = issued.streamToken();
        final String tampered = "X" + token.substring(1);

        // When / Then
        assertThat(issuer.validate(token, 99L)).isInstanceOf(StreamTokenValidationResult.Invalid.class);
        assertThat(expiredVerifier.validate(token, 42L)).isInstanceOf(StreamTokenValidationResult.Invalid.class);
        assertThat(issuer.validate(tampered, 42L)).isInstanceOf(StreamTokenValidationResult.Invalid.class);
        assertThat(issuer.validate("malformed-no-dot", 42L)).isInstanceOf(StreamTokenValidationResult.Invalid.class);
    }

    @Test
    void shouldThrowResourceNotFound_whenIssuingStreamTokenForMissingMedia() {
        // Given
        when(mediaItemRepository.findById(404L)).thenReturn(Optional.empty());
        final ContentAccessPolicy policy = new ContentAccessPolicy(userRepository, mediaItemRepository);
        final StreamTokenService service = new StreamTokenService(
                properties(), mediaItemRepository, policy, Clock.fixed(BASE_TIME, ZoneOffset.UTC));

        // When / Then
        assertThatThrownBy(() -> service.issueStreamToken(7L, 404L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
