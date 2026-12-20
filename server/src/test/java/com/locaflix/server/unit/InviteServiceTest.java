package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.SignupInvite;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.CreateInviteRequest;
import com.locaflix.server.dto.InviteDto;
import com.locaflix.server.dto.SignupWithInviteRequest;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.exception.ConflictException;
import com.locaflix.server.exception.InviteInvalidException;
import com.locaflix.server.repository.SignupInviteRepository;
import com.locaflix.server.repository.UserIdentityRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.AuthService;
import com.locaflix.server.service.InviteService;
import com.locaflix.server.service.SsoAuthService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class InviteServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private SignupInviteRepository inviteRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserIdentityRepository userIdentityRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthService authService;

    @Mock
    private SsoAuthService ssoAuthService;

    private InviteService inviteService;

    @BeforeEach
    void setUp() {
        final LocaflixSecurityProperties securityProps = new LocaflixSecurityProperties(
                "test-secret-key-at-least-32-characters-long",
                3600L,
                604800L,
                14400L,
                10,
                60,
                "admin",
                "admin-pass",
                "Admin",
                "http://192.168.1.50:8080",
                "https://cinema.example.com",
                List.of(),
                List.of());
        inviteService = new InviteService(
                inviteRepository,
                userRepository,
                userIdentityRepository,
                passwordEncoder,
                authService,
                ssoAuthService,
                securityProps,
                FIXED_CLOCK);
    }

    @Test
    void shouldHashInviteTokenAndBuildShareableUrl_whenCreatingInvite() {
        // Given
        when(inviteRepository.save(any(SignupInvite.class))).thenAnswer(inv -> {
            final SignupInvite entity = inv.getArgument(0);
            entity.setId(99L);
            return entity;
        });

        // When
        final InviteDto created = inviteService.createInvite(
                1L,
                new CreateInviteRequest("KID", List.of("KIDS"), "PG", 2, 24L, "For Maya"),
                "https://cinema.example.com");

        // Then
        assertThat(created.id()).isEqualTo(99L);
        assertThat(created.assignedRole()).isEqualTo("KID");
        assertThat(created.allowedContentScopes()).containsExactly("KIDS");
        assertThat(created.inviteToken()).isNotBlank();
        assertThat(created.shareUrl()).isEqualTo("https://cinema.example.com/signup?invite=" + created.inviteToken());
    }

    @Test
    void shouldRejectExpiredRevokedAndExhaustedInvites() {
        // Given
        final SignupInvite expired = activeInvite("tok-expired");
        expired.setExpiresAt(NOW.minusSeconds(1));
        when(inviteRepository.findByInviteTokenHash(InviteService.sha256Hex("tok-expired")))
                .thenReturn(Optional.of(expired));

        final SignupInvite revoked = activeInvite("tok-revoked");
        revoked.setRevokedAt(NOW.minusSeconds(10));
        when(inviteRepository.findByInviteTokenHash(InviteService.sha256Hex("tok-revoked")))
                .thenReturn(Optional.of(revoked));

        final SignupInvite exhausted = activeInvite("tok-exhausted");
        exhausted.setMaxUses(1);
        exhausted.setUsesCount(1);
        when(inviteRepository.findByInviteTokenHash(InviteService.sha256Hex("tok-exhausted")))
                .thenReturn(Optional.of(exhausted));

        // When & Then
        assertThatThrownBy(() -> inviteService.inspectInvite("tok-expired"))
                .isInstanceOf(InviteInvalidException.class)
                .hasMessageContaining("expired");
        assertThatThrownBy(() -> inviteService.inspectInvite("tok-revoked"))
                .isInstanceOf(InviteInvalidException.class)
                .hasMessageContaining("revoked");
        assertThatThrownBy(() -> inviteService.inspectInvite("tok-exhausted"))
                .isInstanceOf(InviteInvalidException.class)
                .hasMessageContaining("maximum number of uses");
    }

    @Test
    void shouldIncrementUsesCountAndRejectDuplicateUsername_whenSigningUpWithInvite() {
        // Given
        final SignupInvite invite = activeInvite("tok-valid");
        when(inviteRepository.findByInviteTokenHash(InviteService.sha256Hex("tok-valid")))
                .thenReturn(Optional.of(invite));
        when(userRepository.existsByUsername("guest1")).thenReturn(false);
        when(userRepository.existsByUsername("taken")).thenReturn(true);
        when(passwordEncoder.encode("secret-pass-123")).thenReturn("$2a$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            final User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });
        when(authService.issueTokenResponse(any(User.class))).thenReturn(new AuthTokenResponse(
                "access", "refresh", 3600L, new UserProfileDto(42L, "guest1", "Guest One", "MEMBER")));

        // When
        final AuthTokenResponse res = inviteService.signupWithInvite(new SignupWithInviteRequest(
                "tok-valid", "guest1", "Guest One", "secret-pass-123", "guest@example.com", null, null));

        // Then
        assertThat(res.accessToken()).isEqualTo("access");
        assertThat(invite.getUsesCount()).isEqualTo(1);

        // Duplicate username check
        invite.setMaxUses(5);
        assertThatThrownBy(() -> inviteService.signupWithInvite(new SignupWithInviteRequest(
                "tok-valid", "taken", "Taken User", "secret-pass-123", null, null, null)))
                .isInstanceOf(ConflictException.class);
    }

    private static SignupInvite activeInvite(final String rawToken) {
        final SignupInvite invite = new SignupInvite();
        invite.setId(1L);
        invite.setInviteTokenHash(InviteService.sha256Hex(rawToken));
        invite.setAssignedRole("MEMBER");
        invite.setAllowedContentScopes("MOVIES,TV_SHOWS");
        invite.setMaxAgeRating("ALL");
        invite.setMaxUses(1);
        invite.setUsesCount(0);
        invite.setExpiresAt(NOW.plusSeconds(3600));
        invite.setCreatedAt(NOW);
        return invite;
    }
}
