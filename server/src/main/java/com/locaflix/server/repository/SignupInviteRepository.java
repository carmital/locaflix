package com.locaflix.server.repository;

import com.locaflix.server.domain.SignupInvite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SignupInviteRepository extends JpaRepository<SignupInvite, Long> {

    Optional<SignupInvite> findByInviteTokenHash(final String inviteTokenHash);

    List<SignupInvite> findAllByOrderByCreatedAtDesc();
}
