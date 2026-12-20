package com.locaflix.server.security;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.dto.StreamTokenResponse;
import com.locaflix.server.dto.StreamTokenResponseBuilder;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StreamTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String KEY_DOMAIN_PREFIX = "locaflix-stream-token:";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final LocaflixSecurityProperties securityProperties;
    private final MediaItemRepository mediaItemRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public StreamTokenResponse issueStreamToken(final Long userId, final Long mediaId) {
        if (!mediaItemRepository.existsById(mediaId)) {
            throw new ResourceNotFoundException("Media item not found: " + mediaId);
        }
        return createSignedToken(userId, mediaId);
    }

    public StreamTokenResponse createSignedToken(final Long userId, final Long mediaId) {
        final Instant expiresAt = Instant.now(clock).plusSeconds(securityProperties.streamTokenExpirationSeconds());
        final String rawPayload = userId + ":" + mediaId + ":" + expiresAt.getEpochSecond();
        final String encodedPayload = URL_ENCODER.encodeToString(rawPayload.getBytes(StandardCharsets.UTF_8));
        final byte[] signatureBytes = computeHmac(encodedPayload);
        final String encodedSignature = URL_ENCODER.encodeToString(signatureBytes);

        return StreamTokenResponseBuilder.builder()
                .streamToken(encodedPayload + "." + encodedSignature)
                .expiresAt(expiresAt)
                .build();
    }

    public StreamTokenValidationResult validate(final String token, final Long expectedMediaId) {
        if (token == null || token.isBlank() || expectedMediaId == null) {
            return new StreamTokenValidationResult.Invalid("Missing stream token or mediaId");
        }
        final int dotIndex = token.indexOf('.');
        if (dotIndex <= 0 || dotIndex != token.lastIndexOf('.') || dotIndex == token.length() - 1) {
            return new StreamTokenValidationResult.Invalid("Malformed stream token");
        }

        final String encodedPayload = token.substring(0, dotIndex);
        final String encodedSignature = token.substring(dotIndex + 1);

        final byte[] providedSignature;
        final String decodedPayload;
        try {
            providedSignature = URL_DECODER.decode(encodedSignature);
            decodedPayload = new String(URL_DECODER.decode(encodedPayload), StandardCharsets.UTF_8);
        } catch (final IllegalArgumentException _) {
            return new StreamTokenValidationResult.Invalid("Invalid Base64 encoding");
        }

        final byte[] expectedSignature = computeHmac(encodedPayload);
        if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
            return new StreamTokenValidationResult.Invalid("Invalid HMAC signature");
        }

        final String[] parts = decodedPayload.split(":");
        if (parts.length != 3) {
            return new StreamTokenValidationResult.Invalid("Invalid payload structure");
        }

        final long userId;
        final long mediaId;
        final long expiresAtEpoch;
        try {
            userId = Long.parseLong(parts[0]);
            mediaId = Long.parseLong(parts[1]);
            expiresAtEpoch = Long.parseLong(parts[2]);
        } catch (final NumberFormatException _) {
            return new StreamTokenValidationResult.Invalid("Invalid numeric claims");
        }

        if (mediaId != expectedMediaId) {
            return new StreamTokenValidationResult.Invalid("Stream token mediaId mismatch");
        }

        final Instant expiresAt = Instant.ofEpochSecond(expiresAtEpoch);
        if (!Instant.now(clock).isBefore(expiresAt)) {
            return new StreamTokenValidationResult.Invalid("Stream token expired");
        }

        return new StreamTokenValidationResult.Valid(userId, mediaId, expiresAt);
    }

    private byte[] computeHmac(final String data) {
        try {
            final Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            final byte[] keyBytes = (KEY_DOMAIN_PREFIX + securityProperties.jwtSecret())
                    .getBytes(StandardCharsets.UTF_8);
            mac.init(new SecretKeySpec(keyBytes, HMAC_ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (final GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }
}
