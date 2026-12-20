package com.locaflix.server.repository;

import com.locaflix.server.domain.SsoProvider;
import com.locaflix.server.domain.UserIdentity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserIdentityRepository extends JpaRepository<UserIdentity, Long> {

    @Query("SELECT ui FROM UserIdentity ui JOIN FETCH ui.user WHERE ui.provider = :provider AND ui.providerSubject = :subject")
    Optional<UserIdentity> findByProviderAndProviderSubjectWithUser(
            @Param("provider") final SsoProvider provider,
            @Param("subject") final String subject);

    List<UserIdentity> findByUserId(final Long userId);

    boolean existsByProviderAndProviderSubject(final SsoProvider provider, final String providerSubject);
}
