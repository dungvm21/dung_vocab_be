package com.example.quizlet.identity.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the refresh token lifecycle: issue → active → revoked,
 * expiry semantics, and revoke() immutability (returns a NEW instance,
 * persisted explicitly by the repository — never mutated in place).
 */
class RefreshTokenTest {

    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");

    private final User user = User.builder()
            .id(1L).username("tester").email("t@example.com")
            .password("hash").role(Role.ROLE_USER).createdAt(NOW)
            .build();

    private RefreshToken liveToken() {
        return RefreshToken.issue(user, "sha256hex", NOW.plus(7, ChronoUnit.DAYS), NOW);
    }

    // ---- issue ----

    @Test
    @DisplayName("issue: not revoked, active within TTL, carries hash + user")
    void issueCreatesActiveToken() {
        RefreshToken token = liveToken();
        assertThat(token.getUser()).isEqualTo(user);
        assertThat(token.getTokenHash()).isEqualTo("sha256hex");
        assertThat(token.getCreatedAt()).isEqualTo(NOW);
        assertThat(token.getExpiresAt()).isEqualTo(NOW.plus(7, ChronoUnit.DAYS));
        assertThat(token.isRevoked()).isFalse();
        assertThat(token.isActive(NOW)).isTrue();
    }

    // ---- expiry ----

    @Test
    @DisplayName("isExpired: true exactly at expiresAt (boundary uses !isAfter)")
    void expiryBoundary() {
        RefreshToken token = liveToken();
        assertThat(token.isExpired(NOW.plus(7, ChronoUnit.DAYS))).isTrue();
        assertThat(token.isExpired(NOW.plus(7, ChronoUnit.DAYS).minusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("expired token is not active even though not revoked")
    void expiredNotActive() {
        RefreshToken token = liveToken();
        Instant later = NOW.plus(8, ChronoUnit.DAYS);
        assertThat(token.isRevoked()).isFalse();
        assertThat(token.isActive(later)).isFalse();
    }

    // ---- revocation ----

    @Test
    @DisplayName("revoke: returns NEW instance with revokedAt set; original untouched")
    void revokeReturnsNewInstance() {
        RefreshToken original = liveToken();
        Instant burnTime = NOW.plus(1, ChronoUnit.HOURS);

        RefreshToken revoked = original.revoke(burnTime);

        // original untouched (immutability — safe to retry after a failed save)
        assertThat(original.isRevoked()).isFalse();
        assertThat(original.getRevokedAt()).isNull();

        // new instance carries the revocation and every other field
        assertThat(revoked).isNotSameAs(original);
        assertThat(revoked.isRevoked()).isTrue();
        assertThat(revoked.getRevokedAt()).isEqualTo(burnTime);
        assertThat(revoked.getId()).isEqualTo(original.getId());
        assertThat(revoked.getTokenHash()).isEqualTo(original.getTokenHash());
        assertThat(revoked.getExpiresAt()).isEqualTo(original.getExpiresAt());
        assertThat(revoked.getCreatedAt()).isEqualTo(original.getCreatedAt());
        assertThat(revoked.isActive(burnTime)).isFalse();
    }

    // ---- combined state ----

    @Test
    @DisplayName("isActive: false when revoked even if unexpired")
    void revokedNotActive() {
        RefreshToken revoked = liveToken().revoke(NOW);
        assertThat(revoked.isActive(NOW)).isFalse();
    }
}
