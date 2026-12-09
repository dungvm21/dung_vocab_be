package com.example.quizlet.identity.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Link between a local user and an external identity provider account.
 *
 * Pure domain model: no Spring, no JPA. The {@code (provider, providerSubject)}
 * pair is the stable login key — the token subject, never the email. Stored as
 * a plain relation row (no aggregate rules of its own), mirrored on the
 * {@code user_identities} table.
 */
@Getter
@Builder
public class UserIdentity {

    private final Long id;

    private final AuthProvider provider;

    /** Opaque, stable account id at the provider (Google token claim {@code sub}). */
    private final String providerSubject;

    /** The local user this external identity belongs to. */
    private final Long userId;

    private final Instant createdAt;

    /** Creates a brand-new external identity link for the given user. */
    public static UserIdentity link(AuthProvider provider, String providerSubject, Long userId) {
        return UserIdentity.builder()
                .provider(provider)
                .providerSubject(providerSubject)
                .userId(userId)
                .createdAt(Instant.now())
                .build();
    }
}
