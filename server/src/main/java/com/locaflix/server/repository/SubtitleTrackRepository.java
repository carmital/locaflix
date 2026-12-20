package com.locaflix.server.repository;

import com.locaflix.server.domain.SubtitleTrack;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SubtitleTrackRepository extends JpaRepository<SubtitleTrack, Long> {

    List<SubtitleTrack> findByMediaItemIdOrderByStreamIndexAsc(final Long mediaItemId);

    Optional<SubtitleTrack> findByMediaItemIdAndStreamIndex(final Long mediaItemId, final int streamIndex);

    void deleteByMediaItemId(final Long mediaItemId);
}
