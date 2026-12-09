package com.example.quizlet.identity.application.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for POST /api/auth/google — the ID token obtained by the
 * frontend from Google (Sign in with Google). The backend fully verifies it.
 */
public record GoogleLoginRequest(
        @NotBlank
        String idToken
) {
}
