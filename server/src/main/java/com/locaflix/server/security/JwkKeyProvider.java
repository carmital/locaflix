package com.locaflix.server.security;

import com.locaflix.server.domain.SsoProvider;
import java.security.PublicKey;
import java.util.Optional;

public interface JwkKeyProvider {

    Optional<PublicKey> resolvePublicKey(
            final SsoProvider provider,
            final String jwksUri,
            final String keyId);
}
