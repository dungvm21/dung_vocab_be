package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import com.example.quizlet.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Refresh-token lifecycle against the real database:
 * rotation burns the presented token; presenting a burnt token again
 * (reuse / theft suspect) revokes EVERY live token of that user.
 *
 * The revocation runs in {@code REQUIRES_NEW} — this test proves it SURVIVES
 * the InvalidCredentialsException thrown in the outer transaction: after the
 * reuse attempt fails, all rows are revoked_at IS NOT NULL.
 */
class RefreshTokenReuseIntegrationTest extends IntegrationTestBase {

    @Autowired
    AuthService authService;

    @Test
    void reuseOfBurntToken_revokesWholeFamily_andSurvivesThe401() {
        String uniq = uniq();
        var reg = authService.register(new RegisterRequest(
                "reuse_" + uniq, "reuse_" + uniq + "@test.io", "Password1"));
        Long userId = reg.id();
        String ref1 = reg.refreshToken();

        // Rotation: ref1 burnt, ref2 issued (same family).
        var rotated = authService.refresh(new TokenRefreshRequest(ref1));
        String ref2 = rotated.refreshToken();
        assertThat(ref2).isNotEqualTo(ref1);

        // Live-token snapshot before reuse: two rows (initial + rotated).
        Integer liveBefore = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, userId);
        assertThat(liveBefore).isEqualTo(1); // ref1 burnt by rotation

        // REUSE of the burnt ref1 → family revocation + uniform 401.
        assertThatThrownBy(() -> authService.refresh(new TokenRefreshRequest(ref1)))
                .isInstanceOf(InvalidCredentialsException.class);

        // REQUIRES_NEW proof: the revocation PERSISTED even though the
        // validate-and-rotate transaction failed with the exception.
        Integer liveAfterReuse = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, userId);
        assertThat(liveAfterReuse).isZero();

        // The rotated sibling ref2 is dead too — the whole family is revoked.
        assertThatThrownBy(() -> authService.refresh(new TokenRefreshRequest(ref2)))
                .isInstanceOf(InvalidCredentialsException.class);

        // A brand-new login starts a fresh, working family.
        var fresh = authService.login(new com.example.quizlet.identity.application.dto.LoginRequest(
                "reuse_" + uniq, "Password1"));
        assertThat(fresh.refreshToken()).isNotEqualTo(ref1);
        assertThat(fresh.refreshToken()).isNotEqualTo(ref2);
        var rotatedAgain = authService.refresh(new TokenRefreshRequest(fresh.refreshToken()));
        assertThat(rotatedAgain.accessToken()).isNotBlank();
    }

    @Test
    void logout_revokesToken_idempotent() {
        String uniq = uniq();
        var reg = authService.register(new RegisterRequest(
                "logout_" + uniq, "logout_" + uniq + "@test.io", "Password1"));
        Long userId = reg.id();

        authService.logout(new TokenRefreshRequest(reg.refreshToken()));
        authService.logout(new TokenRefreshRequest(reg.refreshToken())); // idempotent

        Integer live = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, userId);
        assertThat(live).isZero();
    }
}
