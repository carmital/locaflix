package com.locaflix.server.security;

import com.locaflix.server.domain.SsoProvider;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class HttpJwkKeyProvider implements JwkKeyProvider {

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(5);

    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();
    private final Map<String, CachedJwks> cache = new ConcurrentHashMap<>();

    @Override
    public Optional<PublicKey> resolvePublicKey(
            final SsoProvider provider,
            final String jwksUri,
            final String keyId) {
        if (jwksUri == null || jwksUri.isBlank() || keyId == null || keyId.isBlank()) {
            return Optional.empty();
        }

        final Instant now = Instant.now(clock);
        final CachedJwks existing = cache.get(jwksUri);
        if (existing != null && existing.expiresAt().isAfter(now) && existing.keys().containsKey(keyId)) {
            return Optional.ofNullable(existing.keys().get(keyId));
        }

        final Map<String, PublicKey> refreshed = fetchJwks(provider, jwksUri);
        if (!refreshed.isEmpty()) {
            cache.put(jwksUri, new CachedJwks(refreshed, now.plus(CACHE_TTL)));
            return Optional.ofNullable(refreshed.get(keyId));
        }
        return Optional.empty();
    }

    private Map<String, PublicKey> fetchJwks(final SsoProvider provider, final String jwksUri) {
        try {
            final HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(jwksUri))
                    .timeout(HTTP_TIMEOUT)
                    .GET()
                    .build();
            final HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Failed to fetch JWKS for provider={} status={}", provider, response.statusCode());
                return Map.of();
            }

            final JsonNode root = objectMapper.readTree(response.body());
            final JsonNode keysNode = root.get("keys");
            if (keysNode == null || !keysNode.isArray()) {
                return Map.of();
            }

            final Map<String, PublicKey> keys = new HashMap<>();
            final Base64.Decoder urlDecoder = Base64.getUrlDecoder();
            final KeyFactory rsaFactory = KeyFactory.getInstance("RSA");

            for (final JsonNode keyNode : keysNode) {
                final String kty = keyNode.path("kty").asString("");
                final String kid = keyNode.path("kid").asString("");
                if (!"RSA".equalsIgnoreCase(kty) || kid.isBlank()) {
                    continue;
                }
                final String n = keyNode.path("n").asString("");
                final String e = keyNode.path("e").asString("");
                if (n.isBlank() || e.isBlank()) {
                    continue;
                }
                final BigInteger modulus = new BigInteger(1, urlDecoder.decode(n));
                final BigInteger exponent = new BigInteger(1, urlDecoder.decode(e));
                keys.put(kid, rsaFactory.generatePublic(new RSAPublicKeySpec(modulus, exponent)));
            }
            return Map.copyOf(keys);
        } catch (final Exception ex) {
            log.warn("Unable to load JWKS keys for provider={} uri={}: {}", provider, jwksUri, ex.getMessage());
            return Map.of();
        }
    }

    private record CachedJwks(Map<String, PublicKey> keys, Instant expiresAt) {}
}
