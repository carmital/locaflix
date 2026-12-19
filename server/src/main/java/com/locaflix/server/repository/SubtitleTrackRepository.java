package com.locaflix.server.repository;

import com.locaflix.server.domain.SubtitleTrack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SubtitleTrackRepository extends JpaRepository<SubtitleTrack, Long> {

    List<SubtitleTrack> findByMediaItemIdOrderByStreamIndexAsc(final Long mediaItemId);

    void deleteByMediaItemId(final Long mediaItemId);
}
