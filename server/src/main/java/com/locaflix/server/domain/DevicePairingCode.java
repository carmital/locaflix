package com.locaflix.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "device_pairing_codes",
        indexes = @Index(name = "idx_device_pairing_expires_at", columnList = "expires_at")
)
@Getter
@Setter
@NoArgsConstructor
public class DevicePairingCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_code", nullable = false, unique = true, length = 128)
    private String deviceCode;

    @Column(name = "user_code", nullable = false, unique = true, length = 16)
    private String userCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "client_platform", nullable = false, length = 32)
    private ClientPlatform clientPlatform;

    @Column(name = "device_name", nullable = false, length = 150)
    private String deviceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PairingStatus status = PairingStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedByUser;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public DevicePairingCode(
            final String deviceCode,
            final String userCode,
            final ClientPlatform clientPlatform,
            final String deviceName,
            final Instant expiresAt) {
        this.deviceCode = Objects.requireNonNull(deviceCode, "deviceCode must not be null");
        this.userCode = Objects.requireNonNull(userCode, "userCode must not be null");
        this.clientPlatform = Objects.requireNonNull(clientPlatform, "clientPlatform must not be null");
        this.deviceName = Objects.requireNonNull(deviceName, "deviceName must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        this.status = PairingStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public boolean isExpiredAt(final Instant now) {
        return !now.isBefore(expiresAt);
    }

    public void approveBy(final User user) {
        this.approvedByUser = Objects.requireNonNull(user, "user must not be null");
        this.status = PairingStatus.APPROVED;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
