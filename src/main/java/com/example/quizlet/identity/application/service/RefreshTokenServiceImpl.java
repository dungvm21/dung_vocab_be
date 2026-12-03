package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.port.out.RefreshTokenRepository;
import com.example.quizlet.identity.domain.model.RefreshToken;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Implementation of {@link RefreshTokenService}.
 * <p>
 * Security properties:
 *  - raw token: 256 bits of SecureRandom, Base64-URL — unguessable, shown once
 *  - storage: only SHA-256(token) — DB leak yields useless hashes
 *  - rotation: every successful refresh burns the presented token
 *  - reuse detection: presenting a burnt token revokes every token of the user
 */
@Service
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final int TOKEN_BYTES = 32; // 256 bits

    private final RefreshTokenRepository repository;
    private final Duration refreshTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenServiceImpl(RefreshTokenRepository repository,
                                   @Value("${app.jwt.refresh-expiration-days}") long refreshExpirationDays) {
        this.repository = repository;
        this.refreshTtl = Duration.ofDays(refreshExpirationDays);
    }

    @Override
    @Transactional
    public String issue(User user) {
        String raw = generateRawToken();
        repository.save(RefreshToken.issue(user, sha256Hex(raw), Instant.now().plus(refreshTtl), Instant.now()));
        return raw;
    }

    @Override
    @Transactional
    public User validateAndRotate(String rawRefreshToken) {
        RefreshToken token = repository.findByTokenHash(sha256Hex(rawRefreshToken))
                .orElseThrow(() -> new InvalidCredentialsException("Invalid refresh token"));

        Instant now = Instant.now();
        if (token.isRevoked()) {
            // Token already burnt after use → replay/theft suspect.
            // Kill every remaining session of this user, then refuse.
            repository.revokeAllForUser(token.getUser().getId(), now);
            throw new InvalidCredentialsException("Invalid refresh token");
        }
        if (token.isExpired(now)) {
            throw new InvalidCredentialsException("Invalid refresh token");
        }

        // Rotation — the presented token is burnt. The domain model is
        // immutable, so the revoked state is explicitly persisted.
        repository.save(token.revoke(now));
        return token.getUser();
    }

    @Override
    @Transactional
    public void revoke(String rawRefreshToken) {
        repository.findByTokenHash(sha256Hex(rawRefreshToken))
                .filter(token -> !token.isRevoked())
                .ifPresent(token -> repository.save(token.revoke(Instant.now())));
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
