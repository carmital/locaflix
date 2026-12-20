package com.locaflix.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "signup_invites")
@Getter
@Setter
@NoArgsConstructor
public class SignupInvite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invite_token_hash", nullable = false, unique = true, length = 128)
    private String inviteTokenHash;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "assigned_role", nullable = false, length = 32)
    private String assignedRole = User.ROLE_MEMBER;

    @Column(name = "allowed_content_scopes", nullable = false, length = 255)
    private String allowedContentScopes = User.DEFAULT_CONTENT_SCOPES;

    @Column(name = "max_age_rating", nullable = false, length = 32)
    private String maxAgeRating = User.DEFAULT_MAX_AGE_RATING;

    @Column(name = "max_uses", nullable = false)
    private int maxUses = 1;

    @Column(name = "uses_count", nullable = false)
    private int usesCount = 0;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(final Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public boolean isExhausted() {
        return usesCount >= maxUses;
    }

    public boolean isUsable(final Instant now) {
        return !isRevoked() && !isExpired(now) && !isExhausted();
    }

    public String computeStatus(final Instant now) {
        if (isRevoked()) {
            return "REVOKED";
        }
        if (isExhausted()) {
            return "EXHAUSTED";
        }
        if (isExpired(now)) {
            return "EXPIRED";
        }
        return "ACTIVE";
    }

    public List<String> getAllowedContentScopeList() {
        if (allowedContentScopes == null || allowedContentScopes.isBlank()) {
            return List.of();
        }
        return Arrays.stream(allowedContentScopes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .distinct()
                .toList();
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
