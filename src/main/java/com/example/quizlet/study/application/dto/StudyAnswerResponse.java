package com.example.quizlet.study.application.dto;

import com.example.quizlet.study.domain.model.WordState;

/**
 * Grading result for a single answer, with fresh deck-wide progress.
 */
public record StudyAnswerResponse(
        boolean correct,
        Long cardId,
        Long correctCardId,
        String correctTerm,
        WordState state,
        int consecutiveCorrect,
        DeckProgressResponse deckProgress
) {
}
