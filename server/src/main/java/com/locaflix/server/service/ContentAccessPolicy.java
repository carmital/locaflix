package com.locaflix.server.service;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import com.locaflix.server.domain.User;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.LocaflixUserPrincipal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContentAccessPolicy {

    private static final Set<String> KID_SAFE_RATINGS = Set.of(
            "G", "PG", "U", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G", "TV-PG", "ALL");

    private static final Set<String> KID_SAFE_GENRES = Set.of(
            "kids", "family", "animation", "children");

    private static final Map<String, Integer> RATING_RANK = Map.ofEntries(
            Map.entry("TV-Y", 1),
            Map.entry("G", 1),
            Map.entry("U", 1),
            Map.entry("TV-G", 1),
            Map.entry("TV-Y7", 2),
            Map.entry("TV-Y7-FV", 2),
            Map.entry("PG", 3),
            Map.entry("TV-PG", 3),
            Map.entry("PG-13", 4),
            Map.entry("TV-14", 4),
            Map.entry("12", 4),
            Map.entry("15", 5),
            Map.entry("R", 5),
            Map.entry("TV-MA", 6),
            Map.entry("NC-17", 6),
            Map.entry("18", 6),
            Map.entry("ALL", 99));

    private final UserRepository userRepository;
    private final MediaItemRepository mediaItemRepository;

    public boolean canAccess(final User user, final MediaItem item) {
        if (user == null || item == null) {
            return true;
        }
        if (!user.isActive()) {
            return false;
        }
        if (user.isAdmin()) {
            return true;
        }

        final Set<String> scopes = user.getAllowedContentScopeSet();
        if (scopes.isEmpty()) {
            return false;
        }

        final boolean isKidRole = User.ROLE_KID.equalsIgnoreCase(user.getRole());
        final boolean kidSafe = isKidSafe(item);

        if (isKidRole && !kidSafe) {
            return false;
        }

        final boolean categoryAllowed;
        if (item.getMediaType() == MediaType.MOVIE) {
            if (scopes.contains(User.SCOPE_MOVIES)) {
                categoryAllowed = true;
            } else {
                categoryAllowed = scopes.contains(User.SCOPE_KIDS) && kidSafe;
            }
        } else if (item.getMediaType() == MediaType.EPISODE) {
            if (scopes.contains(User.SCOPE_TV_SHOWS)) {
                categoryAllowed = true;
            } else {
                categoryAllowed = scopes.contains(User.SCOPE_KIDS) && kidSafe;
            }
        } else {
            categoryAllowed = false;
        }

        if (!categoryAllowed) {
            return false;
        }

        return passesAgeRatingCeiling(user.getMaxAgeRating(), item.getAgeRating());
    }

    public boolean isKidSafe(final MediaItem item) {
        if (item == null) {
            return false;
        }
        final String rating = normalizeRating(item.getAgeRating());
        if (rating != null) {
            return KID_SAFE_RATINGS.contains(rating);
        }
        final String genres = item.getGenres();
        if (genres == null || genres.isBlank()) {
            return false;
        }
        final String lowerGenres = genres.toLowerCase(Locale.ROOT);
        return KID_SAFE_GENRES.stream().anyMatch(lowerGenres::contains);
    }

    public void assertCanAccess(final User user, final MediaItem item) {
        if (!canAccess(user, item)) {
            throw new AccessDeniedException(
                    "Your account does not have permission to access this content category or age rating.");
        }
    }

    @Transactional(readOnly = true)
    public void assertCanAccess(final Long userId, final MediaItem item) {
        if (userId == null) {
            return;
        }
        final Optional<User> user = userRepository.findById(userId);
        user.ifPresent(u -> assertCanAccess(u, item));
    }

    @Transactional(readOnly = true)
    public void assertCanAccessMediaId(final Long userId, final Long mediaId) {
        final MediaItem item = mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
        assertCanAccess(userId, item);
    }

    @Transactional(readOnly = true)
    public void assertCurrentUserCanAccess(final MediaItem item) {
        final Long currentUserId = resolveCurrentUserId();
        if (currentUserId != null) {
            assertCanAccess(currentUserId, item);
        }
    }

    @Transactional(readOnly = true)
    public Optional<User> findUser(final Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository.findById(userId);
    }

    private static Long resolveCurrentUserId() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LocaflixUserPrincipal principal) {
            return principal.userId();
        }
        return null;
    }

    private static boolean passesAgeRatingCeiling(final String userMaxRatingRaw, final String itemRatingRaw) {
        final String userMax = normalizeRating(userMaxRatingRaw);
        if (userMax == null || "ALL".equals(userMax)) {
            return true;
        }
        final Integer maxRank = RATING_RANK.get(userMax);
        if (maxRank == null) {
            return true;
        }
        final String itemRating = normalizeRating(itemRatingRaw);
        if (itemRating == null) {
            return maxRank >= RATING_RANK.get("PG-13");
        }
        final Integer itemRank = RATING_RANK.get(itemRating);
        return itemRank != null && itemRank <= maxRank;
    }

    private static String normalizeRating(final String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }
}
