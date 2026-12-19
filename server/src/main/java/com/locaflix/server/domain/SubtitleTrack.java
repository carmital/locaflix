package com.locaflix.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "subtitle_tracks",
        indexes = @Index(name = "idx_subtitle_tracks_media_item", columnList = "media_item_id")
)
@Getter
@Setter
@NoArgsConstructor
public class SubtitleTrack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_item_id", nullable = false)
    private MediaItem mediaItem;

    @Column(name = "stream_index", nullable = false)
    private int streamIndex;

    @Column(name = "language_code", nullable = false, length = 16)
    private String languageCode;

    @Column(name = "label", nullable = false, length = 128)
    private String label;

    @Column(name = "codec", nullable = false, length = 32)
    private String codec;

    @Column(name = "embedded", nullable = false)
    private boolean embedded = true;

    @Column(name = "external_file_path", length = 1024)
    private String externalFilePath;

    public SubtitleTrack(
            final int streamIndex,
            final String languageCode,
            final String label,
            final String codec,
            final boolean embedded,
            final String externalFilePath) {
        if (streamIndex < 0) {
            throw new IllegalArgumentException("streamIndex must not be negative");
        }
        this.streamIndex = streamIndex;
        this.languageCode = Objects.requireNonNull(languageCode, "languageCode must not be null");
        this.label = Objects.requireNonNull(label, "label must not be null");
        this.codec = Objects.requireNonNull(codec, "codec must not be null");
        this.embedded = embedded;
        this.externalFilePath = externalFilePath;
    }
}
