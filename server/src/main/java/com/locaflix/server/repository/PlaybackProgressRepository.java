package com.locaflix.server.repository;

import com.locaflix.server.domain.PlaybackProgress;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PlaybackProgressRepository extends JpaRepository<PlaybackProgress, Long> {

    Optional<PlaybackProgress> findByUserIdAndMediaItemId(final Long userId, final Long mediaItemId);

    List<PlaybackProgress> findByUserIdAndMediaItemIdIn(final Long userId, final Collection<Long> mediaItemIds);

    @Query("""
            SELECT DISTINCT p
            FROM PlaybackProgress p
            JOIN FETCH p.mediaItem m
            LEFT JOIN FETCH m.subtitleTracks
            LEFT JOIN FETCH m.season s
            LEFT JOIN FETCH s.series
            WHERE p.user.id = :userId
              AND p.completed = false
            ORDER BY p.updatedAt DESC
            """)
    List<PlaybackProgress> findContinueWatchingByUserId(@Param("userId") final Long userId);
}
