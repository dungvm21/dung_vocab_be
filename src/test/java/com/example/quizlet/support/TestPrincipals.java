package com.example.quizlet.support;

import com.example.quizlet.identity.domain.model.Role;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.identity.infrastructure.adapter.out.security.UserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Instant;

/**
 * Test fixture: builds a real {@link UserPrincipal} authentication so that
 * {@code @AuthenticationPrincipal UserPrincipal} resolves correctly.
 *
 * spring-security-test's default {@code user()} post-processor produces a
 * plain {@code org.springframework.security.core.userdetails.User}, which is
 * NOT a {@code UserPrincipal} — controllers would see a null principal and
 * NPE. Use {@link #auth(Long)} together with
 * {@code MockMvcRequestBuilders...with(SecurityMockMvcRequestPostProcessors.authentication(...))}.
 */
public final class TestPrincipals {

    private TestPrincipals() {
    }

    /** Authentication whose principal is a {@link UserPrincipal} wrapping a domain User. */
    public static Authentication auth(Long userId) {
        User user = user(userId);
        UserPrincipal principal = new UserPrincipal(user);
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    public static User user(Long userId) {
        return User.builder()
                .id(userId)
                .username("user" + userId)
                .email("user" + userId + "@test.io")
                .password("bcrypt-hash")
                .role(Role.ROLE_USER)
                .createdAt(Instant.parse("2025-01-01T00:00:00Z"))
                .build();
    }
}
