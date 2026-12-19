package com.locaflix.server.domain;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "media_items",
        indexes = {
                @Index(name = "idx_media_items_media_type", columnList = "media_type"),
                @Index(name = "idx_media_items_season_episode", columnList = "season_id, episode_number"),
                @Index(name = "idx_media_items_featured_hero", columnList = "featured_hero")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class MediaItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_type", nullable = false, length = 32)
    private MediaType mediaType = MediaType.MOVIE;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "overview", columnDefinition = "TEXT")
    private String overview;

    @Column(name = "file_path", nullable = false, unique = true, length = 1024)
    private String filePath;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "container_format", nullable = false, length = 32)
    private String containerFormat = "mp4";

    @Column(name = "video_codec", nullable = false, length = 32)
    private String videoCodec = "h264";

    @Enumerated(EnumType.STRING)
    @Column(name = "hdr_format", nullable = false, length = 32)
    private HdrFormat hdrFormat = HdrFormat.SDR;

    @Column(name = "audio_codec", nullable = false, length = 32)
    private String audioCodec = "aac";

    @Column(name = "audio_channels", nullable = false)
    private int audioChannels = 2;

    @Column(name = "width", nullable = false)
    private int width = 1920;

    @Column(name = "height", nullable = false)
    private int height = 1080;

    @Column(name = "resolution_badge", nullable = false, length = 32)
    private String resolutionBadge = "1080p";

    @Column(name = "duration_seconds", nullable = false)
    private double durationSeconds;

    @Column(name = "bitrate_bps", nullable = false)
    private long bitrateBps;

    @Column(name = "release_year")
    private Integer releaseYear;

    @Column(name = "age_rating", length = 32)
    private String ageRating;

    @Column(name = "genres", length = 512)
    private String genres;

    @Column(name = "poster_url", length = 512)
    private String posterUrl;

    @Column(name = "backdrop_url", length = 512)
    private String backdropUrl;

    @Column(name = "featured_hero", nullable = false)
    private boolean featuredHero;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @Column(name = "episode_number")
    private Integer episodeNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "mediaItem", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("streamIndex ASC")
    private List<SubtitleTrack> subtitleTracks = new ArrayList<>();

    public void addSubtitleTrack(final SubtitleTrack track) {
        Objects.requireNonNull(track, "track must not be null");
        subtitleTracks.add(track);
        track.setMediaItem(this);
    }

    public List<String> getGenreList() {
        if (genres == null || genres.isBlank()) {
            return List.of();
        }
        return Arrays.stream(genres.split(","))
                .map(String::trim)
                .filter(genre -> !genre.isEmpty())
                .toList();
    }

    public void setGenreList(final List<String> genreList) {
        if (genreList == null || genreList.isEmpty()) {
            this.genres = null;
            return;
        }
        this.genres = genreList.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(genre -> !genre.isEmpty())
                .distinct()
                .reduce((left, right) -> left + ", " + right)
                .orElse(null);
    }

    public static String deriveResolutionBadge(final int width, final int height) {
        if (width >= 3840 || height >= 2160) {
            return "4K Ultra HD";
        }
        if (width >= 1920 || height >= 1080) {
            return "1080p";
        }
        if (width >= 1280 || height >= 720) {
            return "720p";
        }
        return "SD";
    }

    @PrePersist
    void onCreate() {
        final Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
