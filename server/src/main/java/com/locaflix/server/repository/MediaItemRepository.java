package com.locaflix.server.repository;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.MediaType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MediaItemRepository extends JpaRepository<MediaItem, Long> {

    Optional<MediaItem> findByFilePath(final String filePath);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE m.id = :id
            """)
    Optional<MediaItem> findDetailedById(@Param("id") final Long id);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE m.featuredHero = true
            ORDER BY m.updatedAt DESC
            """)
    List<MediaItem> findFeaturedHeroCandidates();

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE m.mediaType = :mediaType
            ORDER BY m.title ASC
            """)
    List<MediaItem> findByMediaTypeWithDetails(@Param("mediaType") final MediaType mediaType);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE m.season.id = :seasonId
            ORDER BY m.episodeNumber ASC
            """)
    List<MediaItem> findBySeasonIdOrderByEpisodeNumberAsc(@Param("seasonId") final Long seasonId);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE s.series.id = :seriesId
            ORDER BY s.seasonNumber ASC, m.episodeNumber ASC
            """)
    List<MediaItem> findEpisodesBySeriesId(@Param("seriesId") final Long seriesId);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE s.series.id = :seriesId
              AND (
                (s.seasonNumber = :currentSeason AND m.episodeNumber > :currentEpisode)
                OR s.seasonNumber > :currentSeason
              )
            ORDER BY s.seasonNumber ASC, m.episodeNumber ASC
            """)
    List<MediaItem> findFollowingEpisodes(
            @Param("seriesId") final Long seriesId,
            @Param("currentSeason") final int currentSeason,
            @Param("currentEpisode") final int currentEpisode);

    @Query("""
            SELECT DISTINCT m
            FROM MediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE (:search IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:genre IS NULL OR LOWER(COALESCE(m.genres, '')) LIKE LOWER(CONCAT('%', :genre, '%')))
            ORDER BY m.createdAt DESC, m.title ASC
            """)
    List<MediaItem> searchWithDetails(
            @Param("search") final String search,
            @Param("genre") final String genre);
}
