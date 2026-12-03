package com.example.quizlet.study.application.dto;

/**
 * Card snapshot as consumed by the study context (kept free of catalog types).
 */
public record StudyCard(Long cardId, Long deckId, String term, String definition, String hint) {
}
