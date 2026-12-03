package com.example.quizlet.review.domain.model;

import java.time.Instant;

/**
 * Immutable result of one SRS scheduling step — applied to the persisted
 * {@link UserCardProgress} by the service.
 */
public record SrsSchedule(
        int intervalDays,
        int repetition,
        double easeFactor,
        Instant nextReviewDate,
        ReviewStatus status
) {
}
