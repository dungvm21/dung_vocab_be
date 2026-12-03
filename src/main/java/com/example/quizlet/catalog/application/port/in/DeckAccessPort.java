package com.example.quizlet.catalog.application.port.in;

import com.example.quizlet.catalog.application.dto.DeckView;

/**
 * Published access seam for OTHER contexts (study, review): visibility and
 * ownership checks plus a lightweight view of the deck's cards.
 */
public interface DeckAccessPort {

    /**
     * Loads the deck if the caller may view it (public, or owner).
     *
     * @throws com.example.quizlet.shared.domain.exception.ResourceNotFoundException
     *         if the deck is unknown or hidden from the caller (404 semantics)
     */
    DeckView loadViewableDeck(Long deckId, Long userId);

    /**
     * Asserts the caller owns the deck.
     *
     * @throws com.example.quizlet.shared.domain.exception.ResourceNotFoundException
     *         if the deck is unknown
     * @throws org.springframework.security.access.AccessDeniedException
     *         if the caller is not the owner (403 semantics)
     */
    void assertOwned(Long deckId, Long userId);
}
