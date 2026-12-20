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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_MEMBER = "MEMBER";
    public static final String ROLE_KID = "KID";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";

    public static final String SCOPE_MOVIES = "MOVIES";
    public static final String SCOPE_TV_SHOWS = "TV_SHOWS";
    public static final String SCOPE_KIDS = "KIDS";
    public static final String DEFAULT_CONTENT_SCOPES = "MOVIES,TV_SHOWS,KIDS";
    public static final String DEFAULT_MAX_AGE_RATING = "ALL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "role", nullable = false, length = 32)
    private String role = ROLE_USER;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "status", nullable = false, length = 32)
    private String status = STATUS_ACTIVE;

    @Column(name = "allowed_content_scopes", nullable = false, length = 255)
    private String allowedContentScopes = DEFAULT_CONTENT_SCOPES;

    @Column(name = "max_age_rating", nullable = false, length = 32)
    private String maxAgeRating = DEFAULT_MAX_AGE_RATING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public User(final String username, final String passwordHash, final String displayName, final String role) {
        this.username = Objects.requireNonNull(username, "username must not be null");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null");
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.status = STATUS_ACTIVE;
        this.allowedContentScopes = ROLE_KID.equalsIgnoreCase(role) ? SCOPE_KIDS : DEFAULT_CONTENT_SCOPES;
        this.maxAgeRating = ROLE_KID.equalsIgnoreCase(role) ? "PG" : DEFAULT_MAX_AGE_RATING;
        this.createdAt = Instant.now();
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equalsIgnoreCase(role);
    }

    public boolean isActive() {
        return !STATUS_SUSPENDED.equalsIgnoreCase(status);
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

    public Set<String> getAllowedContentScopeSet() {
        return new LinkedHashSet<>(getAllowedContentScopeList());
    }

    public void setAllowedContentScopeList(final List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            this.allowedContentScopes = "";
            return;
        }
        this.allowedContentScopes = scopes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .distinct()
                .collect(Collectors.joining(","));
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (status == null || status.isBlank()) {
            status = STATUS_ACTIVE;
        }
        if (allowedContentScopes == null) {
            allowedContentScopes = DEFAULT_CONTENT_SCOPES;
        }
        if (maxAgeRating == null || maxAgeRating.isBlank()) {
            maxAgeRating = DEFAULT_MAX_AGE_RATING;
        }
    }
}
