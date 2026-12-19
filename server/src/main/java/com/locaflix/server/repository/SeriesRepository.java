package com.locaflix.server.repository;

import com.locaflix.server.domain.Series;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SeriesRepository extends JpaRepository<Series, Long> {

    Optional<Series> findByTitleIgnoreCase(final String title);

    List<Series> findAllByOrderByTitleAsc();

    @Query("""
            SELECT DISTINCT s
            FROM Series s
            LEFT JOIN FETCH s.seasons se
            WHERE s.id = :id
            """)
    Optional<Series> findDetailedById(@Param("id") final Long id);
}
