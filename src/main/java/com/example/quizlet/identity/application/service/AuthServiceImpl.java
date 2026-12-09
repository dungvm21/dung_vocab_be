package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.dto.GoogleLoginRequest;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.identity.application.port.out.CredentialsVerifier;
import com.example.quizlet.identity.application.port.out.GoogleTokenVerifier;
import com.example.quizlet.identity.application.port.out.GoogleUserInfo;
import com.example.quizlet.identity.application.port.out.IdentityRepository;
import com.example.quizlet.identity.application.port.out.PasswordHasher;
import com.example.quizlet.identity.application.port.out.TokenIssuer;
import com.example.quizlet.identity.application.port.out.UserRepository;
import com.example.quizlet.identity.domain.model.AuthProvider;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.identity.domain.model.UserIdentity;
import com.example.quizlet.shared.domain.exception.DuplicateResourceException;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Implementation of the {@link AuthService} use cases: registration, login,
 * external (Google) sign-in, refresh-token rotation, and logout.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final IdentityRepository identityRepository;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final PasswordHasher passwordHasher;
    private final CredentialsVerifier credentialsVerifier;
    private final TokenIssuer tokenIssuer;
    private final RefreshTokenService refreshTokenService;
    private final TransactionTemplate transactionTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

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

            // External-identity users have no local password — reject before
            // any hash comparison. Uniform message (no account-state oracle).
            if (user.getPassword() == null) {
                throw new InvalidCredentialsException("Invalid username or password");
            }

            User authenticated = credentialsVerifier.verify(user.getUsername(), request.password());
            return issueTokens(authenticated);
        } catch (InvalidCredentialsException e) {
            // Uniform message so attackers cannot learn whether the account exists.
            throw new InvalidCredentialsException("Invalid username or password");
        }
    }

    /**
     * Verifies a Google ID token and issues a token pair for the linked user —
     * creating user + identity on first login. The token subject (never the
     * email) is the identity key; a token email belonging to a local account
     * is refused (409, no auto-merge).
     */
    @Override
    public AuthResponse googleLogin(GoogleLoginRequest request) {
        // Verification talks to Google's key servers — outside any transaction.
        GoogleUserInfo info = googleTokenVerifier.verify(request.idToken());

        User existing = findUserByGoogleSubject(info.subject());
        if (existing != null) {
            return issueTokens(existing);
        }

        // First login: create user + identity + tokens atomically (like register).
        try {
            return transactionTemplate.execute(status -> createGoogleUser(info));
        } catch (DataIntegrityViolationException e) {
            // Lost a race against a concurrent first login with the same
            // subject/email — the winning transaction created the user and
            // identity. Re-read in a fresh transaction and finish.
            User winner = findUserByGoogleSubject(info.subject());
            if (winner == null) {
                throw new InvalidCredentialsException("Invalid Google token");
            }
            return issueTokens(winner);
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

    private User findUserByGoogleSubject(String subject) {
        return identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, subject)
                .flatMap(identity -> userRepository.findById(identity.getUserId()))
                .orElse(null);
    }

    /** Runs inside a transaction — caller guarantees atomicity with the identity insert. */
    private AuthResponse createGoogleUser(GoogleUserInfo info) {
        if (userRepository.existsByEmailIgnoreCase(info.email())) {
            // Email belongs to a LOCAL account — never auto-merge (takeover risk).
            throw new DuplicateResourceException(
                    "Email already registered. Please sign in with your password.");
        }
        User user = userRepository.save(User.registerExternal(generateUsername(info.email()), info.email()));
        identityRepository.save(UserIdentity.link(AuthProvider.GOOGLE, info.subject(), user.getId()));
        return issueTokens(user);
    }

    /**
     * Collision-safe username from the email local part: lowercased, only
     * [a-z0-9._], max 45 chars (leaves room for a 4-digit disambiguation
     * suffix), padded when shorter than 3, and re-suffixed while a username
     * collision is detected.
     */
    private String generateUsername(String email) {
        int at = email.indexOf('@');
        String localPart = at >= 0 ? email.substring(0, at) : email;
        String base = localPart.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._]", "")
                .replaceAll("\\.{2,}", ".")
                .replaceAll("^\\.+|\\.+$", "");
        if (base.length() < 3) {
            base = (base.isEmpty() ? "user" : base) + randomDigits(4);
        } else if (base.length() > 45) {
            base = base.substring(0, 45);
        }

        String candidate = base;
        while (userRepository.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + randomDigits(4);
        }
        return candidate;
    }

    private String randomDigits(int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(secureRandom.nextInt(10));
        }
        return sb.toString();
    }
}
