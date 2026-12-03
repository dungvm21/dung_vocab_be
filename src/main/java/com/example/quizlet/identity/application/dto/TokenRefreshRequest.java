package com.example.quizlet.identity.application.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for POST /api/auth/refresh and POST /api/auth/logout.
 */
public record TokenRefreshRequest(
        @NotBlank
        String refreshToken
) {
}
