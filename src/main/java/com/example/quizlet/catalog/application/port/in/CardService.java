package com.example.quizlet.catalog.application.port.in;

import com.example.quizlet.catalog.application.dto.CardRequest;
import com.example.quizlet.catalog.application.dto.CardResponse;

import java.util.List;

/**
 * Card use cases, nested under their deck.
 */
public interface CardService {

    /** Lists all cards of a deck (public decks readable by everyone). */
    List<CardResponse> listByDeck(Long deckId, Long userId);

    /** Adds a new card to a deck. Owner only. */
    CardResponse create(Long deckId, CardRequest request, Long userId);

    /** Updates an existing card. Owner of the containing deck only. */
    CardResponse update(Long deckId, Long cardId, CardRequest request, Long userId);

    /** Deletes an existing card. Owner of the containing deck only. */
    void delete(Long deckId, Long cardId, Long userId);
}
