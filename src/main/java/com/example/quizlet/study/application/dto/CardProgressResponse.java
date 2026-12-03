package com.example.quizlet.study.application.dto;

import com.example.quizlet.study.domain.model.CardProgress;

/**
 * Per-card progress view (star toggle, single-card state).
 */
public record CardProgressResponse(
        Long cardId,
        String state,
        int consecutiveCorrect,
        boolean starred
) {
    public static CardProgressResponse from(CardProgress progress) {
        return new CardProgressResponse(
                progress.getCardId(),
                progress.getState().name(),
                progress.getConsecutiveCorrect(),
                progress.isStarred()
        );
    }
}
