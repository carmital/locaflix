package com.locaflix.server.config;

import jakarta.validation.constraints.NotBlank;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "locaflix.app")
public record LocaflixAppProperties(
        @NotBlank String version,
        @NotBlank String serverName
) {
    public LocaflixAppProperties {
        Objects.requireNonNull(version, "version must not be null");
        Objects.requireNonNull(serverName, "serverName must not be null");
    }
}
