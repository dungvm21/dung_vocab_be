package com.example.quizlet.review.application.dto;

import com.example.quizlet.review.domain.model.ReviewStatus;
import com.example.quizlet.review.domain.model.UserCardProgress;

import java.time.Instant;
import java.util.List;

/**
 * Cards due for review right now, oldest due first.
 */
public record DueReviewsResponse(
        long dueCount,
        Instant serverTime,
        List<ReviewItemResponse> items
) {

    public record ReviewItemResponse(
            Long cardId,
            String term,
            String definition,
            String hint,
            Long deckId,
            ReviewStatus status,
            int intervalDays,
            double easeFactor,
            int repetition,
            Instant nextReviewDate
    ) {
        public static ReviewItemResponse from(UserCardProgress progress, ReviewCard card) {
            return new ReviewItemResponse(
                    progress.getCardId(),
                    card.term(),
                    card.definition(),
                    card.hint(),
                    card.deckId(),
                    progress.getStatus(),
                    progress.getIntervalDays(),
                    progress.getEaseFactor(),
                    progress.getRepetition(),
                    progress.getNextReviewDate()
            );
        }
    }

    public static DueReviewsResponse of(List<ReviewItemResponse> items, Instant now) {
        return new DueReviewsResponse(items.size(), now, items);
    }
}
