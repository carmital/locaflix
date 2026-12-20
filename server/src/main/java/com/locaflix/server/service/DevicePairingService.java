package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.DevicePairingCode;
import com.locaflix.server.domain.PairingStatus;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.DeviceActivateResponse;
import com.locaflix.server.dto.DeviceActivateResponseBuilder;
import com.locaflix.server.dto.DeviceCodeRequest;
import com.locaflix.server.dto.DeviceCodeResponse;
import com.locaflix.server.dto.DeviceCodeResponseBuilder;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.exception.DevicePairingExpiredException;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.DevicePairingCodeRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DevicePairingService {

    public static final long PAIRING_TTL_SECONDS = 300L;
    public static final int POLL_INTERVAL_SECONDS = 3;
    public static final long TV_ACCESS_TOKEN_TTL_SECONDS = 30L * 24 * 3600;
    private static final String QR_URI_PREFIX = "locaflix://pair?code=";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final DevicePairingCodeRepository pairingCodeRepository;
    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthService authService;
    private final LocaflixSecurityProperties securityProperties;
    private final Clock clock;

    @Transactional
    public DeviceCodeResponse initiatePairing(final DeviceCodeRequest request) {
        final Instant now = Instant.now(clock);
        pairingCodeRepository.deleteByExpiresAtBefore(now);

        final ClientPlatform platform = ClientPlatform.fromHeader(request.platform());
        final String deviceCode = generateDeviceCode();
        final String userCode = generateUniqueUserCode();
        final Instant expiresAt = now.plusSeconds(PAIRING_TTL_SECONDS);

        final DevicePairingCode entity = new DevicePairingCode(
                deviceCode,
                userCode,
                platform,
                request.deviceName().trim(),
                expiresAt);
        pairingCodeRepository.save(entity);

        final String compactCode = userCode.replace("-", "");
        log.info("Initiated TV device pairing platform={} deviceName='{}' userCode={}",
                platform, entity.getDeviceName(), userCode);

        return DeviceCodeResponseBuilder.builder()
                .deviceCode(deviceCode)
                .userCode(userCode)
                .qrPayload(QR_URI_PREFIX + compactCode)
                .expiresInSeconds(PAIRING_TTL_SECONDS)
                .pollIntervalSeconds(POLL_INTERVAL_SECONDS)
                .build();
    }

    @Transactional
    public DeviceActivateResponse activateDevice(final Long authenticatedUserId, final String rawUserCode) {
        final String normalizedCode = normalizeUserCode(rawUserCode);
        final DevicePairingCode pairing = pairingCodeRepository.findByUserCode(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Pairing code not found: " + normalizedCode));

        final Instant now = Instant.now(clock);
        if (pairing.isExpiredAt(now)) {
            pairingCodeRepository.delete(pairing);
            throw new DevicePairingExpiredException("Pairing code has expired. Please request a new code on the TV.");
        }
        if (pairing.getStatus() == PairingStatus.APPROVED) {
            throw new IllegalArgumentException("Pairing code has already been activated.");
        }

        final User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + authenticatedUserId));

        pairing.approveBy(user);
        pairingCodeRepository.save(pairing);
        log.info("Approved TV pairing userCode={} device='{}' userId={}",
                normalizedCode, pairing.getDeviceName(), authenticatedUserId);

        return DeviceActivateResponseBuilder.builder()
                .pairedDeviceName(pairing.getDeviceName())
                .clientPlatform(pairing.getClientPlatform())
                .approvedAt(now)
                .build();
    }

    @Transactional
    public DevicePollOutcome pollPairing(final String deviceCode) {
        final DevicePairingCode pairing = pairingCodeRepository.findByDeviceCode(deviceCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Unknown or already consumed device code."));

        final Instant now = Instant.now(clock);
        if (pairing.isExpiredAt(now)) {
            pairingCodeRepository.delete(pairing);
            return new DevicePollOutcome.Expired("Device pairing code has expired.");
        }

        return switch (pairing.getStatus()) {
            case PENDING -> new DevicePollOutcome.Pending();
            case EXPIRED -> {
                pairingCodeRepository.delete(pairing);
                yield new DevicePollOutcome.Expired("Device pairing code has expired.");
            }
            case APPROVED -> {
                final User user = pairing.getApprovedByUser();
                if (user == null) {
                    throw new IllegalStateException("Approved pairing code missing approving user");
                }
                final String tvAccessToken = jwtTokenProvider.generateAccessToken(user, TV_ACCESS_TOKEN_TTL_SECONDS);
                final String refreshToken = jwtTokenProvider.generateRefreshToken(user);
                final UserProfileDto profile = authService.toProfileDto(user);

                // Single-use consumption: delete immediately so the deviceCode cannot be replayed
                pairingCodeRepository.delete(pairing);
                log.info("Completed TV device pairing device='{}' userId={}", pairing.getDeviceName(), user.getId());

                yield new DevicePollOutcome.Approved(
                        tvAccessToken,
                        refreshToken,
                        TV_ACCESS_TOKEN_TTL_SECONDS,
                        profile,
                        securityProperties.localServerUrl(),
                        securityProperties.remoteServerUrl());
            }
        };
    }

    public static String normalizeUserCode(final String rawCode) {
        final String digitsOnly = rawCode == null ? "" : rawCode.replaceAll("[^0-9]", "");
        if (digitsOnly.length() != 6) {
            throw new IllegalArgumentException("Pairing code must contain exactly 6 digits.");
        }
        return digitsOnly.substring(0, 3) + "-" + digitsOnly.substring(3);
    }

    private String generateUniqueUserCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            final int sixDigits = SECURE_RANDOM.nextInt(1_000_000);
            final String formatted = String.format("%03d-%03d", sixDigits / 1000, sixDigits % 1000);
            if (pairingCodeRepository.findByUserCode(formatted).isEmpty()) {
                return formatted;
            }
        }
        throw new IllegalStateException("Unable to generate unique pairing code");
    }

    private static String generateDeviceCode() {
        final byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return URL_ENCODER.encodeToString(randomBytes);
    }
}
