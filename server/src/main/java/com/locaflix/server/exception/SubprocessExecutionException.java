package com.locaflix.server.exception;

public class SubprocessExecutionException extends RuntimeException {

    public SubprocessExecutionException(final String message, final Throwable cause) {
        super(message, cause);
    }

    public SubprocessExecutionException(final String message) {
        super(message);
    }
}
