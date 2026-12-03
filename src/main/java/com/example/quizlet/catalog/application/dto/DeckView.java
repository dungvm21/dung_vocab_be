package com.example.quizlet.catalog.application.dto;

import java.util.List;

/**
 * Lightweight cross-context view of a deck and its cards, returned by the
 * {@code DeckAccessPort}. Carries exactly what study/review flows need —
 * never the catalog domain model itself.
 */
public record DeckView(Long deckId, List<DeckCard> cards) {

    /** One card of the deck, as visible to other contexts. */
    public record DeckCard(Long cardId, String term, String definition, String hint) {
    }
}
