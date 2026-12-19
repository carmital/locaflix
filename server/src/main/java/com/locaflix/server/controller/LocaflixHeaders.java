package com.locaflix.server.controller;

public final class LocaflixHeaders {

    public static final String HEADER_CLIENT_PLATFORM = "X-Locaflix-Client-Platform";
    public static final String HEADER_NETWORK_MODE = "X-Locaflix-Network-Mode";
    public static final String HEADER_USER_ID = "X-Locaflix-User-Id";

    private LocaflixHeaders() {}

    public static boolean isLanNetworkMode(final String networkModeHeader) {
        if (networkModeHeader == null || networkModeHeader.isBlank()) {
            return true;
        }
        return !"WAN".equalsIgnoreCase(networkModeHeader.trim());
    }
}
