package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.User;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.AuthTokenResponseBuilder;
import com.locaflix.server.dto.LoginRequest;
import com.locaflix.server.dto.RefreshTokenRequest;
import com.locaflix.server.dto.UserProfileDto;
import com.locaflix.server.dto.UserProfileDtoBuilder;
import com.locaflix.server.exception.InvalidCredentialsException;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.JwtTokenProvider;
import com.locaflix.server.security.LocaflixUserPrincipal;
import com.locaflix.server.security.TokenValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final LocaflixSecurityProperties securityProperties;

    @Transactional(readOnly = true)
    public AuthTokenResponse login(final LoginRequest request) {
        final User user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid username or password.");
        }
        if (!user.isActive()) {
            throw new InvalidCredentialsException("This account has been suspended by the server administrator.");
        }

        log.info("Authenticated user username={} role={}", user.getUsername(), user.getRole());
        return issueTokenResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthTokenResponse refresh(final RefreshTokenRequest request) {
        final TokenValidationResult validation = jwtTokenProvider.validateRefreshToken(request.refreshToken());
        final LocaflixUserPrincipal principal = switch (validation) {
            case TokenValidationResult.Valid(final var validPrincipal, _) -> validPrincipal;
            case TokenValidationResult.Invalid(_) ->
                    throw new InvalidCredentialsException("Invalid or expired refresh token.");
        };

        final User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new InvalidCredentialsException("User no longer exists."));
        if (!user.isActive()) {
            throw new InvalidCredentialsException("This account has been suspended by the server administrator.");
        }
        return issueTokenResponse(user);
    }

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(final Long userId) {
        final User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return toProfileDto(user);
    }

    public AuthTokenResponse issueTokenResponse(final User user) {
        final String accessToken = jwtTokenProvider.generateAccessToken(user);
        final String refreshToken = jwtTokenProvider.generateRefreshToken(user);
        return AuthTokenResponseBuilder.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresInSeconds(securityProperties.jwtExpirationSeconds())
                .user(toProfileDto(user))
                .build();
    }

    public UserProfileDto toProfileDto(final User user) {
        return UserProfileDtoBuilder.builder()
                .id(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .role(user.getRole())
                .allowedContentScopes(user.getAllowedContentScopeList())
                .maxAgeRating(user.getMaxAgeRating())
                .build();
    }
}
