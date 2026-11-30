package com.university.sis.service;

import org.springframework.http.HttpStatus;

/** A business-rule failure with a message that is safe to show to the user. */
public class SisException extends RuntimeException {
    private final HttpStatus status;

    public SisException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }

    /** The action is not allowed by a registration rule (hold, prerequisite, conflict, full course...). */
    public static SisException blocked(String message) { return new SisException(HttpStatus.CONFLICT, message); }
    public static SisException notFound(String message) { return new SisException(HttpStatus.NOT_FOUND, message); }
    public static SisException badRequest(String message) { return new SisException(HttpStatus.BAD_REQUEST, message); }
}
