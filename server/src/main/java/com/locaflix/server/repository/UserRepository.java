package com.locaflix.server.repository;

import com.locaflix.server.domain.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(final String username);

    Optional<User> findByEmailIgnoreCase(final String email);

    boolean existsByUsername(final String username);

    long countByRoleAndStatus(final String role, final String status);
}
