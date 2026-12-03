package com.example.quizlet.review.application.dto;

/**
 * Card snapshot as consumed by the review context (kept free of catalog types).
 */
public record ReviewCard(Long cardId, Long deckId, String term, String definition, String hint) {
}
