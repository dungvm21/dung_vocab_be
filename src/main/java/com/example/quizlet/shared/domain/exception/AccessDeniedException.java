package com.example.quizlet.shared.domain.exception;

/**
 * Thrown when an authenticated caller attempts an operation they are not
 * allowed to perform (e.g. modifying someone else's deck). Mapped to HTTP 403
 * by the shared web error handler — same body as Spring Security's own
 * {@code AccessDeniedException}, which the security filter chain throws on
 * rule-level denials.
 */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
