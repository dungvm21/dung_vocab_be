package com.example.quizlet.catalog.application.dto;

/**
 * Result of toggling a deck favorite: the deck and the state after the toggle.
 */
public record FavoriteDeckResponse(Long deckId, boolean favorited) {
}
