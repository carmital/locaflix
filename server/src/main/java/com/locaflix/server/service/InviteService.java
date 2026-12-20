package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.SignupInvite;
import com.locaflix.server.domain.User;
import com.locaflix.server.domain.UserIdentity;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.CreateInviteRequest;
import com.locaflix.server.dto.InviteDto;
import com.locaflix.server.dto.InviteDtoBuilder;
import com.locaflix.server.dto.PublicInviteInfoDto;
import com.locaflix.server.dto.PublicInviteInfoDtoBuilder;
import com.locaflix.server.dto.SignupWithInviteRequest;
import com.locaflix.server.exception.ConflictException;
import com.locaflix.server.exception.InviteInvalidException;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.SignupInviteRepository;
import com.locaflix.server.repository.UserIdentityRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.SsoTokenVerificationResult;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class InviteService {

    private static final Set<String> VALID_ROLES = Set.of(User.ROLE_ADMIN, User.ROLE_MEMBER, User.ROLE_KID);
    private static final Set<String> VALID_SCOPES = Set.of(User.SCOPE_MOVIES, User.SCOPE_TV_SHOWS, User.SCOPE_KIDS);
    private static final int RAW_TOKEN_BYTES = 24;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final long DEFAULT_EXPIRES_IN_HOURS = 72L;

    private final SignupInviteRepository inviteRepository;
    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final SsoAuthService ssoAuthService;
    private final LocaflixSecurityProperties securityProperties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public InviteDto createInvite(
            final Long adminUserId,
            final CreateInviteRequest request,
            final String requestOrigin) {
        final String role = normalizeRole(request.assignedRole());
        final List<String> scopes = normalizeScopes(request.allowedContentScopes());
        final String maxAgeRating = resolveMaxAgeRating(role, request.maxAgeRating());
        final int maxUses = request.maxUses() != null ? request.maxUses() : 1;
        final long expiresInHours = request.expiresInHours() != null
                ? request.expiresInHours()
                : DEFAULT_EXPIRES_IN_HOURS;

        final String rawToken = generateRawToken();
        final String tokenHash = sha256Hex(rawToken);
        final Instant now = Instant.now(clock);

        final SignupInvite invite = new SignupInvite();
        invite.setInviteTokenHash(tokenHash);
        invite.setCreatedByUserId(adminUserId);
        invite.setAssignedRole(role);
        invite.setAllowedContentScopes(String.join(",", scopes));
        invite.setMaxAgeRating(maxAgeRating);
        invite.setMaxUses(maxUses);
        invite.setUsesCount(0);
        invite.setExpiresAt(now.plus(expiresInHours, ChronoUnit.HOURS));
        invite.setNote(request.note() != null && !request.note().isBlank() ? request.note().trim() : null);
        invite.setCreatedAt(now);

        final SignupInvite saved = inviteRepository.save(invite);
        final String shareBase = resolveShareBaseUrl(requestOrigin);
        final String shareUrl = shareBase + "/signup?invite=" + rawToken;

        log.info("Created signup invite id={} role={} scopes={} maxUses={} byAdminId={}",
                saved.getId(), role, scopes, maxUses, adminUserId);
        return toDto(saved, now, rawToken, shareUrl);
    }

    @Transactional(readOnly = true)
    public List<InviteDto> listInvites() {
        final Instant now = Instant.now(clock);
        return inviteRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(inv -> toDto(inv, now, null, null))
                .toList();
    }

    @Transactional
    public void revokeInvite(final Long inviteId) {
        final SignupInvite invite = inviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResourceNotFoundException("Invite not found: " + inviteId));
        if (invite.getRevokedAt() == null) {
            invite.setRevokedAt(Instant.now(clock));
            inviteRepository.save(invite);
            log.info("Revoked signup invite id={}", inviteId);
        }
    }

    @Transactional(readOnly = true)
    public PublicInviteInfoDto inspectInvite(final String rawToken) {
        final Instant now = Instant.now(clock);
        final SignupInvite invite = requireUsableInvite(rawToken, now);
        return PublicInviteInfoDtoBuilder.builder()
                .assignedRole(invite.getAssignedRole())
                .allowedContentScopes(invite.getAllowedContentScopeList())
                .maxAgeRating(invite.getMaxAgeRating())
                .note(invite.getNote())
                .expiresAt(invite.getExpiresAt())
                .remainingUses(Math.max(0, invite.getMaxUses() - invite.getUsesCount()))
                .ssoProviders(ssoAuthService.listProviders())
                .build();
    }

    @Transactional
    public AuthTokenResponse signupWithInvite(final SignupWithInviteRequest request) {
        final Instant now = Instant.now(clock);
        final SignupInvite invite = requireUsableInvite(request.inviteToken(), now);

        final String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new ConflictException("Username '" + normalizedUsername + "' is already taken.");
        }

        final boolean isSsoSignup = request.ssoProvider() != null && !request.ssoProvider().isBlank();
        SsoTokenVerificationResult.Verified verifiedSso = null;
        final String passwordHash;

        if (isSsoSignup) {
            if (request.ssoIdToken() == null || request.ssoIdToken().isBlank()) {
                throw new IllegalArgumentException("ssoIdToken is required for SSO invite signup.");
            }
            verifiedSso = ssoAuthService.verifyTokenForOnboarding(request.ssoProvider(), request.ssoIdToken());
            if (userIdentityRepository.existsByProviderAndProviderSubject(
                    verifiedSso.provider(), verifiedSso.subject())) {
                throw new ConflictException("This SSO identity is already registered with an existing account.");
            }
            passwordHash = passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID());
        } else {
            if (request.password() == null || request.password().length() < MIN_PASSWORD_LENGTH) {
                throw new IllegalArgumentException(
                        "Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
            }
            passwordHash = passwordEncoder.encode(request.password());
        }

        final User newUser = new User(
                normalizedUsername,
                passwordHash,
                request.displayName().trim(),
                invite.getAssignedRole());
        newUser.setAllowedContentScopes(invite.getAllowedContentScopes());
        newUser.setMaxAgeRating(invite.getMaxAgeRating());
        newUser.setStatus(User.STATUS_ACTIVE);

        final String effectiveEmail = verifiedSso != null && verifiedSso.email() != null
                ? verifiedSso.email()
                : (request.email() != null && !request.email().isBlank()
                        ? request.email().trim().toLowerCase(Locale.ROOT)
                        : null);
        newUser.setEmail(effectiveEmail);

        final User savedUser = userRepository.save(newUser);

        if (verifiedSso != null) {
            userIdentityRepository.save(new UserIdentity(
                    savedUser, verifiedSso.provider(), verifiedSso.subject(), verifiedSso.email()));
        }

        invite.setUsesCount(invite.getUsesCount() + 1);
        inviteRepository.save(invite);

        log.info("Completed invited signup username={} role={} scopes={} inviteId={} sso={}",
                savedUser.getUsername(),
                savedUser.getRole(),
                savedUser.getAllowedContentScopes(),
                invite.getId(),
                isSsoSignup);

        return authService.issueTokenResponse(savedUser);
    }

    private SignupInvite requireUsableInvite(final String rawToken, final Instant now) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InviteInvalidException("Invite token is missing or invalid.");
        }
        final SignupInvite invite = inviteRepository.findByInviteTokenHash(sha256Hex(rawToken.trim()))
                .orElseThrow(() -> new InviteInvalidException("This invite link is invalid or does not exist."));
        if (invite.isRevoked()) {
            throw new InviteInvalidException("This invite link has been revoked by the server administrator.");
        }
        if (invite.isExpired(now)) {
            throw new InviteInvalidException("This invite link has expired.");
        }
        if (invite.isExhausted()) {
            throw new InviteInvalidException("This invite link has already reached its maximum number of uses.");
        }
        return invite;
    }

    private String generateRawToken() {
        final byte[] bytes = new byte[RAW_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256Hex(final String raw) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String resolveShareBaseUrl(final String requestOrigin) {
        if (requestOrigin != null && !requestOrigin.isBlank()) {
            return stripTrailingSlash(requestOrigin.trim());
        }
        final String remote = securityProperties.remoteServerUrl();
        if (remote != null && !remote.isBlank() && !remote.endsWith(".local")) {
            return stripTrailingSlash(remote);
        }
        return stripTrailingSlash(securityProperties.localServerUrl());
    }

    private static String stripTrailingSlash(final String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String normalizeRole(final String roleRaw) {
        final String normalized = roleRaw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid role: " + roleRaw + ". Allowed roles: ADMIN, MEMBER, KID.");
        }
        return normalized;
    }

    private static List<String> normalizeScopes(final List<String> scopes) {
        final List<String> normalized = scopes.stream()
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
        for (final String scope : normalized) {
            if (!VALID_SCOPES.contains(scope)) {
                throw new IllegalArgumentException(
                        "Invalid content scope: " + scope + ". Allowed scopes: MOVIES, TV_SHOWS, KIDS.");
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("At least one content scope is required.");
        }
        return normalized;
    }

    private static String resolveMaxAgeRating(final String role, final String requestedRating) {
        if (requestedRating != null && !requestedRating.isBlank()) {
            return requestedRating.trim().toUpperCase(Locale.ROOT);
        }
        return User.ROLE_KID.equals(role) ? "PG" : User.DEFAULT_MAX_AGE_RATING;
    }

    private static InviteDto toDto(
            final SignupInvite invite,
            final Instant now,
            final String rawToken,
            final String shareUrl) {
        return InviteDtoBuilder.builder()
                .id(invite.getId())
                .assignedRole(invite.getAssignedRole())
                .allowedContentScopes(invite.getAllowedContentScopeList())
                .maxAgeRating(invite.getMaxAgeRating())
                .maxUses(invite.getMaxUses())
                .usesCount(invite.getUsesCount())
                .expiresAt(invite.getExpiresAt())
                .revokedAt(invite.getRevokedAt())
                .note(invite.getNote())
                .status(invite.computeStatus(now))
                .createdAt(invite.getCreatedAt())
                .inviteToken(rawToken)
                .shareUrl(shareUrl)
                .build();
    }
}
