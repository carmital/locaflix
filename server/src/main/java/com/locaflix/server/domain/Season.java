package com.locaflix.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "seasons",
        uniqueConstraints = @UniqueConstraint(name = "uq_seasons_series_number", columnNames = {"series_id", "season_number"})
)
@Getter
@Setter
@NoArgsConstructor
public class Season {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "series_id", nullable = false)
    private Series series;

    @Column(name = "season_number", nullable = false)
    private int seasonNumber;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @OneToMany(mappedBy = "season", fetch = FetchType.LAZY)
    @OrderBy("episodeNumber ASC")
    private List<MediaItem> episodes = new ArrayList<>();

    public Season(final Series series, final int seasonNumber, final String title) {
        if (seasonNumber < 0) {
            throw new IllegalArgumentException("seasonNumber must not be negative");
        }
        this.series = Objects.requireNonNull(series, "series must not be null");
        this.seasonNumber = seasonNumber;
        this.title = Objects.requireNonNull(title, "title must not be null");
    }
}
