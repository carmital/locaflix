package com.locaflix.server.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "locaflix.security")
public record LocaflixSecurityProperties(
        @NotBlank @Size(min = 32) String jwtSecret,
        @Min(60) long jwtExpirationSeconds,
        @Min(300) long refreshExpirationSeconds,
        @Min(60) long streamTokenExpirationSeconds,
        @Min(1) int loginRateLimitMaxAttempts,
        @Min(1) long loginRateLimitWindowSeconds,
        @NotBlank String bootstrapAdminUsername,
        @NotBlank String bootstrapAdminPassword,
        @NotBlank String bootstrapAdminDisplayName,
        String localServerUrl,
        String remoteServerUrl,
        List<String> allowedOrigins,
        List<String> allowedOriginPatterns
) {
    public LocaflixSecurityProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        allowedOriginPatterns = allowedOriginPatterns == null ? List.of() : List.copyOf(allowedOriginPatterns);
        localServerUrl = (localServerUrl == null || localServerUrl.isBlank()) ? "http://localhost:8080" : localServerUrl;
        remoteServerUrl = remoteServerUrl == null ? "" : remoteServerUrl;
    }
}
