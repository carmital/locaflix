package com.locaflix.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "playback_progress",
        uniqueConstraints = @UniqueConstraint(name = "uq_playback_progress_user_media", columnNames = {"user_id", "media_item_id"}),
        indexes = @Index(name = "idx_playback_progress_user_updated", columnList = "user_id, completed, updated_at")
)
@Getter
@Setter
@NoArgsConstructor
public class PlaybackProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_item_id", nullable = false)
    private MediaItem mediaItem;

    @Column(name = "position_seconds", nullable = false)
    private double positionSeconds;

    @Column(name = "duration_seconds", nullable = false)
    private double durationSeconds;

    @Column(name = "completed", nullable = false)
    private boolean completed;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_client_platform", nullable = false, length = 32)
    private ClientPlatform lastClientPlatform = ClientPlatform.WEB;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public PlaybackProgress(
            final User user,
            final MediaItem mediaItem,
            final double positionSeconds,
            final double durationSeconds,
            final boolean completed,
            final ClientPlatform lastClientPlatform) {
        if (positionSeconds < 0 || durationSeconds < 0) {
            throw new IllegalArgumentException("positionSeconds and durationSeconds must not be negative");
        }
        this.user = Objects.requireNonNull(user, "user must not be null");
        this.mediaItem = Objects.requireNonNull(mediaItem, "mediaItem must not be null");
        this.positionSeconds = positionSeconds;
        this.durationSeconds = durationSeconds;
        this.completed = completed;
        this.lastClientPlatform = Objects.requireNonNull(lastClientPlatform, "lastClientPlatform must not be null");
        this.updatedAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touchUpdatedAt() {
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }
}
