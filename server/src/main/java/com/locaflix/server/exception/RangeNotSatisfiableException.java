package com.locaflix.server.exception;

import lombok.Getter;

@Getter
public class RangeNotSatisfiableException extends RuntimeException {

    private final long contentLength;

    public RangeNotSatisfiableException(final String message, final long contentLength) {
        super(message);
        this.contentLength = contentLength;
    }
}
