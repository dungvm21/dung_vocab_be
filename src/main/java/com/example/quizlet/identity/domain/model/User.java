package com.example.quizlet.identity.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Application user (identity context aggregate root).
 *
 * Pure domain model: no Spring Security, no JPA. The security adapter wraps
 * it in a {@code UserPrincipal}; the persistence adapter maps it to
 * {@code UserEntity}.
 */
@Getter
@Builder
public class User {

    private final Long id;

    private final String username;

    private final String email;

    /**
     * BCrypt hash — never store or expose the raw password.
     * Null for users created via an external identity provider (no local
     * password; the login path rejects them before any hash comparison).
     */
    private final String password;

    private final Role role;

    private final Instant createdAt;

    /**
     * Creates a brand-new user (registration). Sets the creation timestamp —
     * there is no JPA lifecycle hook in the domain model.
     */
    public static User register(String username, String email, String passwordHash) {
        return User.builder()
                .username(username)
                .email(email)
                .password(passwordHash)
                .role(Role.ROLE_USER)
                .createdAt(Instant.now())
                .build();
    }

    /**
     * Creates a user from an external identity provider (e.g. Google sign-in).
     * No local password — password-based login is impossible for this user.
     */
    public static User registerExternal(String username, String email) {
        return User.builder()
                .username(username)
                .email(email)
                .password(null)
                .role(Role.ROLE_USER)
                .createdAt(Instant.now())
                .build();
    }

    /** Authority string used by the security adapter (single role per user). */
    public String authority() {
        return role.name();
    }
}
