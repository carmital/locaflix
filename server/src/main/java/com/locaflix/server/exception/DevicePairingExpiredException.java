package com.locaflix.server.exception;

public class DevicePairingExpiredException extends RuntimeException {

    public DevicePairingExpiredException(final String message) {
        super(message);
    }
}
