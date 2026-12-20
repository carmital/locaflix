package com.locaflix.server.component;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.SqliteWalConfig;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.DevicePairingCode;
import com.locaflix.server.domain.PairingStatus;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.DevicePairingCodeRepository;
import com.locaflix.server.repository.UserRepository;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(SqliteWalConfig.class)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DevicePairingRepositorySliceTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("pairing-repo-slice.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private DevicePairingCodeRepository pairingCodeRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldPersistLookupApproveAndDeleteExpiredPairingCodes_whenRepositoryQueried() {
        // Given
        final User approver = userRepository.saveAndFlush(new User("tv-approver", "hashed", "Approver", "ADMIN"));
        final Instant now = Instant.parse("2026-12-20T00:00:00Z");

        final DevicePairingCode active = pairingCodeRepository.saveAndFlush(new DevicePairingCode(
                "dev-code-active-123",
                "842-910",
                ClientPlatform.APPLE_TV,
                "Living Room Apple TV",
                now.plusSeconds(300)));
        pairingCodeRepository.saveAndFlush(new DevicePairingCode(
                "dev-code-expired-456",
                "111-222",
                ClientPlatform.ANDROID_TV,
                "Bedroom Shield TV",
                now.minusSeconds(30)));

        // When
        final DevicePairingCode byUserCode = pairingCodeRepository.findByUserCode("842-910").orElseThrow();
        byUserCode.approveBy(approver);
        pairingCodeRepository.saveAndFlush(byUserCode);

        final long deletedExpired = pairingCodeRepository.deleteByExpiresAtBefore(now);
        final DevicePairingCode reloaded = pairingCodeRepository.findByDeviceCode(active.getDeviceCode()).orElseThrow();

        // Then
        assertThat(deletedExpired).isEqualTo(1L);
        assertThat(pairingCodeRepository.findByUserCode("111-222")).isEmpty();
        assertThat(reloaded.getStatus()).isEqualTo(PairingStatus.APPROVED);
        assertThat(reloaded.getApprovedByUser()).isNotNull();
        assertThat(reloaded.getApprovedByUser().getUsername()).isEqualTo("tv-approver");
    }
}
