package com.example.quizlet.catalog.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A flashcard set ("deck") owned by exactly one user — the catalog context
 * aggregate root. Decks may be public (discoverable/searchable by everyone)
 * or private.
 *
 * Pure domain model: the creator is referenced by id/username (no identity
 * context import); persistence maps this to {@code DeckEntity} with its
 * {@code Card} children (cascade ALL + orphanRemoval, ordered by id ASC).
 */
@Getter
@Builder
public class Deck {

    private Long id;

    private String title;

    private String description;

    /** Free-form category label, e.g. "English", "IELTS", "Biology". */
    private String category;

    private final Long creatorId;

    private final String creatorUsername;

    private final Instant createdAt;

    private boolean isPublic;

    /** Cards in this deck — deck lifecycle drives card lifecycle. */
    @Builder.Default
    private List<Card> cards = new ArrayList<>();

    public static Deck register(String title, String description, String category,
                                boolean isPublic, Long creatorId, Instant now) {
        return Deck.builder()
                .title(title)
                .description(description)
                .category(category)
                .isPublic(isPublic)
                .creatorId(creatorId)
                .createdAt(now)
                .cards(new ArrayList<>())
                .build();
    }

    /**
     * Creates a private fork of a source deck for the given creator: a brand
     * new aggregate (null id), always {@code isPublic = false}, fresh
     * timestamp, and the source cards copied WITHOUT ids or deckId (fresh
     * identity is issued on insert; the copy never references the source).
     * The source deck is not modified.
     */
    public static Deck fork(Deck source, Long newCreatorId, Instant now) {
        Deck copy = Deck.builder()
                .title(source.getTitle())
                .description(source.getDescription())
                .category(source.getCategory())
                .creatorId(newCreatorId)
                .createdAt(now)
                .isPublic(false)
                .cards(new ArrayList<>())
                .build();
        for (Card card : source.getCards()) {
            copy.cards.add(Card.builder()
                    .term(card.getTerm())
                    .definition(card.getDefinition())
                    .hint(card.getHint())
                    .build());
        }
        return copy;
    }

    /** Anyone may read public decks; private decks only their owner. */
    public boolean isViewableBy(Long userId) {
        return isPublic || isOwnedBy(userId);
    }

    public boolean isOwnedBy(Long userId) {
        return userId != null && userId.equals(creatorId);
    }

    /** Full update by the owner. */
    public void updateDetails(String title, String description, String category, boolean isPublic) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.isPublic = isPublic;
    }

    /** Unmodifiable view of the cards (insertion order = id ASC as loaded). */
    public List<Card> getCards() {
        return Collections.unmodifiableList(cards);
    }
}
