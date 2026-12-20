package com.locaflix.server.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "locaflix.network")
public record LocaflixNetworkProperties(
        boolean mdnsEnabled,
        @NotBlank String mdnsServiceType,
        @NotBlank String mdnsServiceName
) {
    public static final String DEFAULT_SERVICE_TYPE = "_locaflix._tcp.local.";

    public LocaflixNetworkProperties {
        mdnsServiceType = (mdnsServiceType == null || mdnsServiceType.isBlank())
                ? DEFAULT_SERVICE_TYPE
                : mdnsServiceType.trim();
        mdnsServiceName = (mdnsServiceName == null || mdnsServiceName.isBlank())
                ? "Locaflix"
                : mdnsServiceName.trim();
    }
}
