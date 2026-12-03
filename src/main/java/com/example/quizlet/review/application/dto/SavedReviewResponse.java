package com.example.quizlet.review.application.dto;

import com.example.quizlet.review.domain.model.ReviewStatus;
import com.example.quizlet.review.domain.model.UserCardProgress;

import java.time.Instant;

/**
 * Result of saving a single card to the review queue (due immediately).
 */
public record SavedReviewResponse(
        Long cardId,
        boolean saved,          // true = newly added, false = already in queue
        ReviewStatus status,
        Instant nextReviewDate
) {
    public static SavedReviewResponse of(UserCardProgress progress, boolean newlySaved) {
        return new SavedReviewResponse(
                progress.getCardId(),
                newlySaved,
                progress.getStatus(),
                progress.getNextReviewDate()
        );
    }
}
