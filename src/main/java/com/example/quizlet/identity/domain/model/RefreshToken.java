package com.example.quizlet.identity.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Persisted refresh token (opaque, identity context).
 *
 * Lifecycle: issued at login/refresh → revoked when used (rotation) or at
 * logout. Presenting an already-revoked token is treated as theft and revokes
 * every token of that user (enforced by the use-case service).
 *
 * Pure domain model — hashing/encoding of the raw token happens in the
 * application service; persistence maps this to {@code RefreshTokenEntity}.
 */
@Getter
@Builder
public class RefreshToken {

    private final Long id;

    private final User user;

    /** SHA-256 hex of the raw token. The raw value is never persisted. */
    private final String tokenHash;

    private final Instant expiresAt;

    /** NULL = still valid. */
    private final Instant revokedAt;

    private final Instant createdAt;

    public static RefreshToken issue(User user, String tokenHash, Instant expiresAt, Instant now) {
        return RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .createdAt(now)
                .build();
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && !isExpired(now);
    }

    /** Burns the token (rotation or logout). */
    public RefreshToken revoke(Instant now) {
        return RefreshToken.builder()
                .id(id)
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .revokedAt(now)
                .createdAt(createdAt)
                .build();
    }
}
