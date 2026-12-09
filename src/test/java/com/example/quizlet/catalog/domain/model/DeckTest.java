package com.example.quizlet.catalog.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for deck visibility & ownership semantics (the security-relevant
 * core of the catalog): public decks readable by anyone, private decks only
 * by the owner, and private decks hidden (404-like) from strangers.
 */
class DeckTest {

    private static final Long OWNER_ID = 1L;
    private static final Long STRANGER_ID = 2L;
    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");

    private Deck deck(boolean isPublic) {
        return Deck.builder()
                .id(10L)
                .title("Animals")
                .creatorId(OWNER_ID)
                .creatorUsername("owner")
                .isPublic(isPublic)
                .createdAt(NOW)
                .cards(new java.util.ArrayList<>())
                .build();
    }

    // ---- visibility ----

    @Test
    @DisplayName("public deck: visible to anonymous (null), owner, stranger")
    void publicDeckVisibleToAll() {
        Deck deck = deck(true);
        assertThat(deck.isViewableBy(null)).isTrue();
        assertThat(deck.isViewableBy(OWNER_ID)).isTrue();
        assertThat(deck.isViewableBy(STRANGER_ID)).isTrue();
    }

    @Test
    @DisplayName("private deck: visible ONLY to its owner — anonymous and strangers are blind")
    void privateDeckVisibleToOwnerOnly() {
        Deck deck = deck(false);
        assertThat(deck.isViewableBy(null)).isFalse();
        assertThat(deck.isViewableBy(STRANGER_ID)).isFalse();
        assertThat(deck.isViewableBy(OWNER_ID)).isTrue();
    }

    // ---- ownership ----

    @Test
    @DisplayName("isOwnedBy: null userId never owns (anonymous can never modify)")
    void anonymousNeverOwns() {
        assertThat(deck(true).isOwnedBy(null)).isFalse();
    }

    @Test
    @DisplayName("isOwnedBy: exactly the creator id")
    void ownershipMatchesCreator() {
        assertThat(deck(true).isOwnedBy(OWNER_ID)).isTrue();
        assertThat(deck(true).isOwnedBy(STRANGER_ID)).isFalse();
    }

    // ---- mutation ----

    @Test
    @DisplayName("updateDetails: changes all editable fields, not creator/createdAt")
    void updateChangesEditableFieldsOnly() {
        Deck deck = deck(true);
        deck.updateDetails("New", "Desc", "IELTS", false);

        assertThat(deck.getTitle()).isEqualTo("New");
        assertThat(deck.getDescription()).isEqualTo("Desc");
        assertThat(deck.getCategory()).isEqualTo("IELTS");
        assertThat(deck.isPublic()).isFalse();
        assertThat(deck.getCreatorId()).isEqualTo(OWNER_ID);
        assertThat(deck.getCreatedAt()).isEqualTo(NOW);
    }

    // ---- cards ----

    @Test
    @DisplayName("getCards: unmodifiable view; insertion order preserved")
    void cardsViewIsUnmodifiable() {
        Deck deck = deck(true);
        assertThat(deck.getCards()).isEmpty();

        Deck withCards = Deck.builder()
                .id(10L).title("T").creatorId(OWNER_ID).creatorUsername("owner")
                .isPublic(true).createdAt(NOW)
                .cards(new java.util.ArrayList<>(List.of(
                        Card.builder().id(1L).deckId(10L).term("t").definition("d").build(),
                        Card.builder().id(2L).deckId(10L).term("t2").definition("d2").build())))
                .build();

        assertThat(withCards.getCards()).extracting(Card::getId).containsExactly(1L, 2L);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> withCards.getCards().add(null))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // ---- registration ----

    @Test
    @DisplayName("register: factory stamps createdAt, starts with empty card list")
    void registerInitializes() {
        Deck deck = Deck.register("T", "D", "C", true, OWNER_ID, NOW);
        assertThat(deck.getTitle()).isEqualTo("T");
        assertThat(deck.isPublic()).isTrue();
        assertThat(deck.getCreatorId()).isEqualTo(OWNER_ID);
        assertThat(deck.getCreatedAt()).isEqualTo(NOW);
        assertThat(deck.getCards()).isEmpty();
    }

    // ---- fork ----

    private static final Instant FORK_TIME = Instant.parse("2026-12-09T00:00:00Z");

    private Deck deckWithCards(boolean isPublic) {
        return Deck.builder()
                .id(10L)
                .title("Animals")
                .description("D")
                .category("C")
                .creatorId(OWNER_ID)
                .creatorUsername("owner")
                .isPublic(isPublic)
                .createdAt(NOW)
                .cards(new java.util.ArrayList<>(List.of(
                        Card.builder().id(1L).deckId(10L).term("cat").definition("miao").hint("pet").build(),
                        Card.builder().id(2L).deckId(10L).term("dog").definition("woof").build())))
                .build();
    }

    @Test
    @DisplayName("fork: new aggregate — null id, private, caller-owned, fresh createdAt, cards copied id-less in order")
    void forkCreatesIndependentPrivateCopy() {
        Deck source = deckWithCards(true);

        Deck copy = Deck.fork(source, STRANGER_ID, FORK_TIME);

        assertThat(copy.getId()).isNull();
        assertThat(copy.isPublic()).isFalse();
        assertThat(copy.getCreatorId()).isEqualTo(STRANGER_ID);
        assertThat(copy.getCreatedAt()).isEqualTo(FORK_TIME);
        assertThat(copy.getTitle()).isEqualTo("Animals");
        assertThat(copy.getDescription()).isEqualTo("D");
        assertThat(copy.getCategory()).isEqualTo("C");
        assertThat(copy.getCards()).extracting(Card::getTerm, Card::getDefinition, Card::getHint)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("cat", "miao", "pet"),
                        org.assertj.core.groups.Tuple.tuple("dog", "woof", null));
        assertThat(copy.getCards()).extracting(Card::getId)
                .containsOnlyNulls();
        assertThat(copy.getCards()).extracting(Card::getDeckId)
                .containsOnlyNulls();
    }

    @Test
    @DisplayName("fork: source deck is never modified")
    void forkLeavesSourceUntouched() {
        Deck source = deckWithCards(true);

        Deck.fork(source, STRANGER_ID, FORK_TIME);

        assertThat(source.getId()).isEqualTo(10L);
        assertThat(source.isPublic()).isTrue();
        assertThat(source.getCreatorId()).isEqualTo(OWNER_ID);
        assertThat(source.getCreatedAt()).isEqualTo(NOW);
        assertThat(source.getCards()).extracting(Card::getId).containsExactly(1L, 2L);
        assertThat(source.getCards()).extracting(Card::getDeckId).containsExactly(10L, 10L);
    }

    @Test
    @DisplayName("fork: empty deck forks to an empty private deck")
    void forkOfEmptyDeckStaysEmpty() {
        Deck copy = Deck.fork(deck(true), STRANGER_ID, FORK_TIME);

        assertThat(copy.getCards()).isEmpty();
        assertThat(copy.isPublic()).isFalse();
    }
}