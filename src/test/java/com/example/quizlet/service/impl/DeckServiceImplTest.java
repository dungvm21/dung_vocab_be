package com.example.quizlet.service.impl;

import com.example.quizlet.entity.Card;
import com.example.quizlet.entity.Deck;
import com.example.quizlet.entity.User;
import com.example.quizlet.event.DeckDeletedEvent;
import com.example.quizlet.exception.ResourceNotFoundException;
import com.example.quizlet.repository.CardProgressRepository;
import com.example.quizlet.repository.DeckRepository;
import com.example.quizlet.repository.StudyAttemptRepository;
import com.example.quizlet.repository.UserCardProgressRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DeckServiceImpl#delete}: owner guard, learner
 * snapshot across the three study tables, event publication contract.
 * (Deck deletion itself relies on DB-level ON DELETE CASCADE — V8.)
 */
@ExtendWith(MockitoExtension.class)
class DeckServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long LEARNER_ID = 2L;
    private static final Long OTHER_LEARNER_ID = 3L;
    private static final Long DECK_ID = 10L;

    @Mock
    private DeckRepository deckRepository;
    @Mock
    private CardProgressRepository cardProgressRepository;
    @Mock
    private StudyAttemptRepository studyAttemptRepository;
    @Mock
    private UserCardProgressRepository userCardProgressRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeckServiceImpl service;

    private final User owner = User.builder().id(OWNER_ID).username("owner").build();
    private final User learner = User.builder().id(LEARNER_ID).username("learner").build();
    private final User otherLearner = User.builder().id(OTHER_LEARNER_ID).username("learner2").build();

    @Test
    @DisplayName("delete: non-owner → AccessDeniedException, nothing deleted")
    void deleteNonOwnerForbidden() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck(owner)));

        assertThatThrownBy(() -> service.delete(DECK_ID, learner))
                .isInstanceOf(AccessDeniedException.class);
        verify(deckRepository, never()).delete(any(Deck.class));
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("delete: unknown deck → 404")
    void deleteUnknownDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(DECK_ID, owner))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete: collects learners from all three tables, dedups by id, excludes owner")
    void deleteSnapshotsAndDedupsLearners() {
        Deck deck = deck(owner, card(100L), card(101L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        // Same learner returned by two different tables → must receive ONE email.
        when(studyAttemptRepository.findUsersByDeckId(DECK_ID))
                .thenReturn(List.of(learner, otherLearner));
        when(cardProgressRepository.findUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));
        when(userCardProgressRepository.findUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));

        service.delete(DECK_ID, owner);

        verify(deckRepository).delete(deck);
        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        DeckDeletedEvent event = captor.getValue();

        assertThat(event.deckTitle()).isEqualTo("Animals");
        assertThat(event.ownerUsername()).isEqualTo("owner");
        assertThat(event.learners())
                .extracting(User::getId)
                .containsExactlyInAnyOrder(LEARNER_ID, OTHER_LEARNER_ID);
    }

    @Test
    @DisplayName("delete: no learners → deck deleted, no event published")
    void deleteWithoutLearnersPublishesNothing() {
        Deck deck = deck(owner);
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyAttemptRepository.findUsersByDeckId(DECK_ID)).thenReturn(List.of());

        service.delete(DECK_ID, owner);

        verify(deckRepository).delete(deck);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(cardProgressRepository, never()).findUsersByCardIds(anyList());
    }

    @Test
    @DisplayName("delete: owner who also studied their own deck gets no self-notification")
    void deleteExcludesOwnerFromLearners() {
        Deck deck = deck(owner, card(100L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyAttemptRepository.findUsersByDeckId(DECK_ID)).thenReturn(List.of(owner));
        when(cardProgressRepository.findUsersByCardIds(anyList())).thenReturn(List.of(owner, learner));
        when(userCardProgressRepository.findUsersByCardIds(anyList())).thenReturn(List.of());

        service.delete(DECK_ID, owner);

        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().learners())
                .extracting(User::getId)
                .containsExactly(LEARNER_ID);
    }

    // ---------- helpers ----------

    private Deck deck(User creator, Card... cards) {
        Deck deck = Deck.builder()
                .id(DECK_ID)
                .title("Animals")
                .creator(creator)
                .build();
        for (Card card : cards) {
            deck.getCards().add(card);
        }
        return deck;
    }

    private Card card(Long id) {
        return Card.builder().id(id).term("t").definition("d").build();
    }
}
