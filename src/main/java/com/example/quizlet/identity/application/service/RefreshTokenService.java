package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.domain.model.User;

/**
 * Refresh-token lifecycle use cases (identity-internal application service).
 */
public interface RefreshTokenService {

    /** Creates a new token row and returns the raw (shown-once) token. */
    String issue(User user);

    /**
     * Validates the presented raw token and burns it (rotation).
     * Presenting an already-burnt token revokes ALL of the user's tokens.
     *
     * @return the owning user
     */
    User validateAndRotate(String rawRefreshToken);

    /** Revokes the token if it exists and is still live. Idempotent. */
    void revoke(String rawRefreshToken);
}
