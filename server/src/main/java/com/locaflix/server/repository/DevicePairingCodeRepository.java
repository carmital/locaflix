package com.locaflix.server.repository;

import com.locaflix.server.domain.DevicePairingCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DevicePairingCodeRepository extends JpaRepository<DevicePairingCode, Long> {

    Optional<DevicePairingCode> findByDeviceCode(final String deviceCode);

    Optional<DevicePairingCode> findByUserCode(final String userCode);

    long deleteByExpiresAtBefore(final Instant cutoff);
}
