package com.example.quizlet.shared.domain.exception;

/**
 * Thrown when presented credentials are missing, wrong, expired or revoked.
 * Mapped to HTTP 401 by the shared web error handler (same body as Spring
 * Security's {@code BadCredentialsException}, which may also surface from the
 * security machinery itself).
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
