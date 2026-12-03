package com.example.quizlet.catalog.domain.model;

import lombok.Builder;
import lombok.Getter;

/**
 * A single flashcard: a term and its definition, optionally with a hint or
 * usage example. Belongs to exactly one deck (referenced by id).
 *
 * Pure domain model — persistence maps this to {@code CardEntity}.
 */
@Getter
@Builder
public class Card {

    private final Long id;

    private String term;

    private String definition;

    /** Optional hint or usage example shown during study. */
    private String hint;

    private final Long deckId;

    /** Full update by the owner. */
    public void updateDetails(String term, String definition, String hint) {
        this.term = term;
        this.definition = definition;
        this.hint = hint;
    }
}
