package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixSsoProperties;
import com.locaflix.server.domain.SsoProvider;
import com.locaflix.server.domain.User;
import com.locaflix.server.domain.UserIdentity;
import com.locaflix.server.dto.AuthTokenResponse;
import com.locaflix.server.dto.LinkedIdentityDto;
import com.locaflix.server.dto.LinkedIdentityDtoBuilder;
import com.locaflix.server.dto.SsoCallbackRequest;
import com.locaflix.server.dto.SsoProviderDto;
import com.locaflix.server.dto.SsoProviderDtoBuilder;
import com.locaflix.server.exception.ConflictException;
import com.locaflix.server.exception.InvalidCredentialsException;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.UserIdentityRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.security.SsoTokenVerificationResult;
import com.locaflix.server.security.SsoTokenVerifier;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SsoAuthService {

    private final LocaflixSsoProperties ssoProperties;
    private final SsoTokenVerifier ssoTokenVerifier;
    private final UserIdentityRepository userIdentityRepository;
    private final UserRepository userRepository;
    private final AuthService authService;

    public List<SsoProviderDto> listProviders() {
        return Arrays.stream(SsoProvider.values())
                .map(provider -> {
                    final LocaflixSsoProperties.ProviderConfig cfg = ssoProperties.configFor(provider);
                    return SsoProviderDtoBuilder.builder()
                            .provider(provider.name())
                            .displayName(provider.displayName())
                            .clientId(cfg.isConfiguredAndEnabled() ? cfg.clientId() : "")
                            .authorizationEndpoint(cfg.effectiveAuthorizationEndpoint(provider))
                            .enabled(cfg.isConfiguredAndEnabled())
                            .build();
                })
                .filter(SsoProviderDto::enabled)
                .toList();
    }

    @Transactional
    public AuthTokenResponse authenticateWithSso(final SsoCallbackRequest request) {
        final SsoProvider provider = SsoProvider.fromString(request.provider());
        final SsoTokenVerificationResult.Verified verified = verifyOrThrow(provider, request.idToken());

        final Optional<UserIdentity> existingIdentity =
                userIdentityRepository.findByProviderAndProviderSubjectWithUser(provider, verified.subject());

        final User user;
        if (existingIdentity.isPresent()) {
            user = existingIdentity.get().getUser();
        } else if (verified.email() != null && !verified.email().isBlank()) {
            final User matchedByEmail = userRepository.findByEmailIgnoreCase(verified.email())
                    .orElseThrow(() -> new InvalidCredentialsException(
                            "No Locaflix account is linked to this " + provider.displayName()
                                    + " account. Ask your server admin for a signup invite link."));
            userIdentityRepository.save(new UserIdentity(
                    matchedByEmail, provider, verified.subject(), verified.email()));
            user = matchedByEmail;
        } else {
            throw new InvalidCredentialsException(
                    "No Locaflix account is linked to this " + provider.displayName()
                            + " account. Ask your server admin for a signup invite link.");
        }

        if (!user.isActive()) {
            throw new InvalidCredentialsException("This account has been suspended by the server administrator.");
        }

        log.info("Authenticated SSO user username={} provider={}", user.getUsername(), provider);
        return authService.issueTokenResponse(user);
    }

    @Transactional
    public LinkedIdentityDto linkIdentity(final Long userId, final SsoCallbackRequest request) {
        final SsoProvider provider = SsoProvider.fromString(request.provider());
        final SsoTokenVerificationResult.Verified verified = verifyOrThrow(provider, request.idToken());

        final User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        final Optional<UserIdentity> existing =
                userIdentityRepository.findByProviderAndProviderSubjectWithUser(provider, verified.subject());
        if (existing.isPresent()) {
            if (!existing.get().getUser().getId().equals(userId)) {
                throw new ConflictException(
                        "This " + provider.displayName() + " account is already linked to another Locaflix user.");
            }
            return toDto(existing.get());
        }

        final UserIdentity saved = userIdentityRepository.save(
                new UserIdentity(user, provider, verified.subject(), verified.email()));
        if ((user.getEmail() == null || user.getEmail().isBlank()) && verified.email() != null) {
            user.setEmail(verified.email());
            userRepository.save(user);
        }

        log.info("Linked SSO provider={} to userId={}", provider, userId);
        return toDto(saved);
    }

    public SsoTokenVerificationResult.Verified verifyTokenForOnboarding(
            final String providerRaw,
            final String idToken) {
        final SsoProvider provider = SsoProvider.fromString(providerRaw);
        return verifyOrThrow(provider, idToken);
    }

    private SsoTokenVerificationResult.Verified verifyOrThrow(
            final SsoProvider provider,
            final String idToken) {
        return switch (ssoTokenVerifier.verify(provider, idToken)) {
            case SsoTokenVerificationResult.Verified verified -> verified;
            case SsoTokenVerificationResult.Rejected(final var reason) ->
                    throw new InvalidCredentialsException(reason);
        };
    }

    private static LinkedIdentityDto toDto(final UserIdentity identity) {
        return LinkedIdentityDtoBuilder.builder()
                .provider(identity.getProvider().name())
                .email(identity.getEmail())
                .linkedAt(identity.getLinkedAt())
                .build();
    }
}
