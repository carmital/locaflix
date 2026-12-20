package com.locaflix.server.exception;

public class TranscodeException extends RuntimeException {

    public TranscodeException(final String message) {
        super(message);
    }

    public TranscodeException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
