package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.identity.application.port.out.CredentialsVerifier;
import com.example.quizlet.identity.application.port.out.PasswordHasher;
import com.example.quizlet.identity.application.port.out.TokenIssuer;
import com.example.quizlet.identity.application.port.out.UserRepository;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.shared.domain.exception.DuplicateResourceException;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementation of the {@link AuthService} use cases: registration, login,
 * refresh-token rotation, and logout.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final CredentialsVerifier credentialsVerifier;
    private final TokenIssuer tokenIssuer;
    private final RefreshTokenService refreshTokenService;

    /**
     * Creates a new user with ROLE_USER and issues a token pair.
     */
    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsernameIgnoreCase(request.username())) {
            throw new DuplicateResourceException("Username is already taken: " + request.username());
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("Email is already registered: " + request.email());
        }

        // Never persist the raw password.
        User user = userRepository.save(
                User.register(request.username(), request.email(), passwordHasher.encode(request.password())));
        return issueTokens(user);
    }

    /**
     * Authenticates by username or email, then issues a token pair.
     * Throws InvalidCredentialsException (mapped to 401) on failure.
     */
    @Override
    public AuthResponse login(LoginRequest request) {
        try {
            User user = userRepository.findByUsername(request.usernameOrEmail())
                    .or(() -> userRepository.findByEmail(request.usernameOrEmail()))
                    .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password"));

            User authenticated = credentialsVerifier.verify(user.getUsername(), request.password());
            return issueTokens(authenticated);
        } catch (InvalidCredentialsException e) {
            // Uniform message so attackers cannot learn whether the account exists.
            throw new InvalidCredentialsException("Invalid username or password");
        }
    }

    /**
     * Exchanges a valid refresh token for a fresh pair (rotation happens inside
     * RefreshTokenService — the presented token is burnt on use).
     */
    @Override
    @Transactional
    public AuthResponse refresh(TokenRefreshRequest request) {
        User user = refreshTokenService.validateAndRotate(request.refreshToken());
        return issueTokens(user);
    }

    /**
     * Revokes the refresh token. Idempotent — unknown tokens are ignored.
     * The current access token simply expires after ≤ its short TTL.
     */
    @Override
    @Transactional
    public void logout(TokenRefreshRequest request) {
        refreshTokenService.revoke(request.refreshToken());
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = tokenIssuer.generateToken(user);
        String refreshToken = refreshTokenService.issue(user);
        return AuthResponse.of(accessToken, refreshToken, user);
    }
}
