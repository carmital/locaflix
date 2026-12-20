package com.locaflix.server.service;

import com.locaflix.server.domain.User;
import com.locaflix.server.domain.UserIdentity;
import com.locaflix.server.dto.AdminUserDto;
import com.locaflix.server.dto.AdminUserDtoBuilder;
import com.locaflix.server.dto.LinkedIdentityDto;
import com.locaflix.server.dto.LinkedIdentityDtoBuilder;
import com.locaflix.server.dto.UpdateUserAccessRequest;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.UserIdentityRepository;
import com.locaflix.server.repository.UserRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final Set<String> VALID_ROLES = Set.of(User.ROLE_ADMIN, User.ROLE_MEMBER, User.ROLE_KID);
    private static final Set<String> VALID_SCOPES = Set.of(User.SCOPE_MOVIES, User.SCOPE_TV_SHOWS, User.SCOPE_KIDS);

    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getId))
                .map(this::toAdminUserDto)
                .toList();
    }

    @Transactional
    public AdminUserDto updateUserAccess(
            final Long userId,
            final UpdateUserAccessRequest request) {
        final User user = findUserOrThrow(userId);
        final String newRole = normalizeRole(request.role());
        final List<String> newScopes = normalizeScopes(request.allowedContentScopes());

        if (user.isAdmin() && !User.ROLE_ADMIN.equals(newRole)) {
            assertNotLastActiveAdmin(user, "demote");
        }

        user.setRole(newRole);
        user.setAllowedContentScopeList(newScopes);
        if (request.maxAgeRating() != null && !request.maxAgeRating().isBlank()) {
            user.setMaxAgeRating(request.maxAgeRating().trim().toUpperCase(Locale.ROOT));
        } else if (User.ROLE_KID.equals(newRole)) {
            user.setMaxAgeRating("PG");
        } else {
            user.setMaxAgeRating(User.DEFAULT_MAX_AGE_RATING);
        }

        final User saved = userRepository.save(user);
        log.info("Updated user access userId={} role={} scopes={} maxAgeRating={}",
                userId, saved.getRole(), saved.getAllowedContentScopes(), saved.getMaxAgeRating());
        return toAdminUserDto(saved);
    }

    @Transactional
    public AdminUserDto suspendUser(final Long userId) {
        final User user = findUserOrThrow(userId);
        if (user.isAdmin() && user.isActive()) {
            assertNotLastActiveAdmin(user, "suspend");
        }
        user.setStatus(User.STATUS_SUSPENDED);
        final User saved = userRepository.save(user);
        log.info("Suspended user userId={} username={}", userId, saved.getUsername());
        return toAdminUserDto(saved);
    }

    @Transactional
    public AdminUserDto activateUser(final Long userId) {
        final User user = findUserOrThrow(userId);
        user.setStatus(User.STATUS_ACTIVE);
        final User saved = userRepository.save(user);
        log.info("Activated user userId={} username={}", userId, saved.getUsername());
        return toAdminUserDto(saved);
    }

    @Transactional
    public void deleteUser(final Long userId) {
        final User user = findUserOrThrow(userId);
        if (user.isAdmin() && user.isActive()) {
            assertNotLastActiveAdmin(user, "delete");
        }
        userRepository.delete(user);
        log.info("Deleted user userId={} username={}", userId, user.getUsername());
    }

    private User findUserOrThrow(final Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private void assertNotLastActiveAdmin(final User target, final String action) {
        final long activeAdmins = userRepository.countByRoleAndStatus(User.ROLE_ADMIN, User.STATUS_ACTIVE);
        if (activeAdmins <= 1L) {
            throw new IllegalArgumentException(
                    "Cannot " + action + " the last active administrator account (" + target.getUsername() + ").");
        }
    }

    private static String normalizeRole(final String rawRole) {
        final String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid role: " + rawRole + ". Allowed: ADMIN, MEMBER, KID.");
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
                        "Invalid content scope: " + scope + ". Allowed: MOVIES, TV_SHOWS, KIDS.");
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("At least one content scope is required.");
        }
        return normalized;
    }

    private AdminUserDto toAdminUserDto(final User user) {
        final List<LinkedIdentityDto> identities = userIdentityRepository.findByUserId(user.getId()).stream()
                .map(AdminUserService::toLinkedIdentityDto)
                .toList();
        return AdminUserDtoBuilder.builder()
                .id(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .email(user.getEmail())
                .role(user.getRole())
                .status(user.getStatus())
                .allowedContentScopes(user.getAllowedContentScopeList())
                .maxAgeRating(user.getMaxAgeRating())
                .linkedIdentities(identities)
                .createdAt(user.getCreatedAt())
                .build();
    }

    private static LinkedIdentityDto toLinkedIdentityDto(final UserIdentity identity) {
        return LinkedIdentityDtoBuilder.builder()
                .provider(identity.getProvider().name())
                .email(identity.getEmail())
                .linkedAt(identity.getLinkedAt())
                .build();
    }
}
