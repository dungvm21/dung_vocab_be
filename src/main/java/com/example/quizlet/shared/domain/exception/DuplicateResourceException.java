package com.example.quizlet.shared.domain.exception;

/**
 * Thrown on uniqueness violations such as a duplicate username or email.
 * Mapped to HTTP 409 by the shared web error handler.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
