package com.locaflix.server.security;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_DISPLAY_NAME = "name";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_TYPE = "typ";

    private final LocaflixSecurityProperties securityProperties;
    private final Clock clock;

    public String generateAccessToken(final User user) {
        return generateToken(user, TOKEN_TYPE_ACCESS, securityProperties.jwtExpirationSeconds());
    }

    public String generateAccessToken(final User user, final long ttlSeconds) {
        return generateToken(user, TOKEN_TYPE_ACCESS, ttlSeconds);
    }

    public String generateRefreshToken(final User user) {
        return generateToken(user, TOKEN_TYPE_REFRESH, securityProperties.refreshExpirationSeconds());
    }

    public TokenValidationResult validateAccessToken(final String token) {
        return validateToken(token, TOKEN_TYPE_ACCESS);
    }

    public TokenValidationResult validateRefreshToken(final String token) {
        return validateToken(token, TOKEN_TYPE_REFRESH);
    }

    private String generateToken(final User user, final String tokenType, final long ttlSeconds) {
        final Instant now = Instant.now(clock);
        final Instant expiresAt = now.plusSeconds(ttlSeconds);

        return Jwts.builder()
                .subject(user.getUsername())
                .claim(CLAIM_USER_ID, user.getId())
                .claim(CLAIM_DISPLAY_NAME, user.getDisplayName())
                .claim(CLAIM_ROLE, user.getRole())
                .claim(CLAIM_TOKEN_TYPE, tokenType)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();
    }

    private TokenValidationResult validateToken(final String token, final String expectedType) {
        if (token == null || token.isBlank()) {
            return new TokenValidationResult.Invalid("Token is blank");
        }
        try {
            final Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .clock(() -> Date.from(Instant.now(clock)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            final String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (!expectedType.equals(tokenType)) {
                return new TokenValidationResult.Invalid("Unexpected token type: " + tokenType);
            }

            final Number userIdNumber = claims.get(CLAIM_USER_ID, Number.class);
            final String username = claims.getSubject();
            final String displayName = claims.get(CLAIM_DISPLAY_NAME, String.class);
            final String role = claims.get(CLAIM_ROLE, String.class);

            if (userIdNumber == null || username == null || displayName == null || role == null) {
                return new TokenValidationResult.Invalid("Token missing required claims");
            }

            final LocaflixUserPrincipal principal = new LocaflixUserPrincipal(
                    userIdNumber.longValue(), username, displayName, role);
            return new TokenValidationResult.Valid(principal, tokenType);
        } catch (final JwtException | IllegalArgumentException ex) {
            return new TokenValidationResult.Invalid(ex.getMessage());
        }
    }

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(securityProperties.jwtSecret().getBytes(StandardCharsets.UTF_8));
    }
}
