package com.locaflix.server.repository;

import com.locaflix.server.domain.Season;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SeasonRepository extends JpaRepository<Season, Long> {

    Optional<Season> findBySeriesIdAndSeasonNumber(final Long seriesId, final int seasonNumber);

    List<Season> findBySeriesIdOrderBySeasonNumberAsc(final Long seriesId);
}
