package com.example.quizlet.catalog.application.service;

import com.example.quizlet.catalog.application.event.DeckDeletedEvent;
import com.example.quizlet.catalog.application.port.out.DeckRepository;
import com.example.quizlet.catalog.application.port.out.ReviewParticipantReader;
import com.example.quizlet.catalog.application.port.out.StudyParticipantReader;
import com.example.quizlet.catalog.domain.model.Card;
import com.example.quizlet.catalog.domain.model.Deck;
import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.domain.exception.AccessDeniedException;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.ArrayList;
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
    private StudyParticipantReader studyParticipantReader;
    @Mock
    private ReviewParticipantReader reviewParticipantReader;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeckServiceImpl service;

    private final DeckLearner learner = new DeckLearner(LEARNER_ID, "learner", "learner@example.com");
    private final DeckLearner otherLearner = new DeckLearner(OTHER_LEARNER_ID, "learner2", "learner2@example.com");
    private final DeckLearner ownerLearner = new DeckLearner(OWNER_ID, "owner", "owner@example.com");

    @Test
    @DisplayName("delete: non-owner → AccessDeniedException, nothing deleted")
    void deleteNonOwnerForbidden() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck("owner")));

        assertThatThrownBy(() -> service.delete(DECK_ID, LEARNER_ID))
                .isInstanceOf(AccessDeniedException.class);
        verify(deckRepository, never()).delete(any(Deck.class));
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("delete: unknown deck → 404")
    void deleteUnknownDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(DECK_ID, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete: collects learners from all three tables, dedups by id, excludes owner")
    void deleteSnapshotsAndDedupsLearners() {
        Deck deck = deck("owner", card(100L), card(101L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        // Same learner returned by two different tables → must receive ONE email.
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID))
                .thenReturn(List.of(learner, otherLearner));
        when(studyParticipantReader.findCardProgressUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));
        when(reviewParticipantReader.findUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));

        service.delete(DECK_ID, OWNER_ID);

        verify(deckRepository).delete(deck);
        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        DeckDeletedEvent event = captor.getValue();

        assertThat(event.deckTitle()).isEqualTo("Animals");
        assertThat(event.ownerUsername()).isEqualTo("owner");
        assertThat(event.learners())
                .extracting(DeckLearner::userId)
                .containsExactlyInAnyOrder(LEARNER_ID, OTHER_LEARNER_ID);
    }

    @Test
    @DisplayName("delete: no learners → deck deleted, no event published")
    void deleteWithoutLearnersPublishesNothing() {
        Deck deck = deck("owner");
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID)).thenReturn(List.of());

        service.delete(DECK_ID, OWNER_ID);

        verify(deckRepository).delete(deck);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(studyParticipantReader, never()).findCardProgressUsersByCardIds(anyList());
        verify(reviewParticipantReader, never()).findUsersByCardIds(anyList());
    }

    @Test
    @DisplayName("delete: owner who also studied their own deck gets no self-notification")
    void deleteExcludesOwnerFromLearners() {
        Deck deck = deck("owner", card(100L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID)).thenReturn(List.of(ownerLearner));
        when(studyParticipantReader.findCardProgressUsersByCardIds(anyList()))
                .thenReturn(List.of(ownerLearner, learner));
        when(reviewParticipantReader.findUsersByCardIds(anyList())).thenReturn(List.of());

        service.delete(DECK_ID, OWNER_ID);

        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().learners())
                .extracting(DeckLearner::userId)
                .containsExactly(LEARNER_ID);
    }

    // ---------- helpers ----------

    private Deck deck(String ownerUsername, Card... cards) {
        return Deck.builder()
                .id(DECK_ID)
                .title("Animals")
                .creatorId(OWNER_ID)
                .creatorUsername(ownerUsername)
                .cards(new ArrayList<>(List.of(cards)))
                .build();
    }

    private Card card(Long id) {
        return Card.builder().id(id).term("t").definition("d").deckId(DECK_ID).build();
    }
}
