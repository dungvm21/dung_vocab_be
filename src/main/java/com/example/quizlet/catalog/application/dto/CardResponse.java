package com.example.quizlet.catalog.application.dto;

import com.example.quizlet.catalog.domain.model.Card;

/**
 * Response payload for a card.
 */
public record CardResponse(
        Long id,
        String term,
        String definition,
        String hint,
        Long deckId
) {
    public static CardResponse from(Card card) {
        return new CardResponse(
                card.getId(),
                card.getTerm(),
                card.getDefinition(),
                card.getHint(),
                card.getDeckId()
        );
    }
}
