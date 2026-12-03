package com.example.quizlet.catalog.application.event;

import com.example.quizlet.shared.application.port.out.DeckLearner;

import java.util.List;

/**
 * Published (inside the deleting transaction) when an owner deletes a deck.
 * The listener runs only AFTER the commit, so a successful deck deletion is
 * the single trigger — a rollback never sends notifications.
 *
 * @param deckTitle     title at deletion time (deck row will be gone)
 * @param ownerUsername who deleted it
 * @param learners      users who studied the deck (owner excluded, deduplicated)
 */
public record DeckDeletedEvent(String deckTitle, String ownerUsername, List<DeckLearner> learners) {
}
