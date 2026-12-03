package com.example.quizlet.review.application.dto;

import com.example.quizlet.review.domain.model.ReviewStatus;
import com.example.quizlet.review.domain.model.UserCardProgress;

import java.time.Instant;

/**
 * Result of submitting a review: fresh SRS schedule for the card.
 */
public record ReviewResponse(
        Long cardId,
        int quality,
        ReviewStatus status,
        int intervalDays,
        double easeFactor,
        int repetition,
        Instant nextReviewDate
) {
    public static ReviewResponse from(UserCardProgress progress, int quality) {
        return new ReviewResponse(
                progress.getCardId(),
                quality,
                progress.getStatus(),
                progress.getIntervalDays(),
                progress.getEaseFactor(),
                progress.getRepetition(),
                progress.getNextReviewDate()
        );
    }
}
