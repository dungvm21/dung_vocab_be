package com.example.quizlet.identity.application.port.in;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;

/**
 * Authentication use cases: registration, login, refresh-token rotation and
 * logout. Issues a short-lived JWT access token plus an opaque, DB-backed
 * refresh token on every successful authentication.
 */
public interface AuthService {

    /** Creates a new user with ROLE_USER and issues a token pair. */
    AuthResponse register(RegisterRequest request);

    /** Authenticates by username or email, then issues a token pair. */
    AuthResponse login(LoginRequest request);

    /** Exchanges a valid refresh token for a fresh pair (rotation: old burnt). */
    AuthResponse refresh(TokenRefreshRequest request);

    /** Revokes the refresh token. Idempotent — unknown tokens are ignored. */
    void logout(TokenRefreshRequest request);
}
