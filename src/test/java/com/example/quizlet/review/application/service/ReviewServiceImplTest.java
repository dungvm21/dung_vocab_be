package com.example.quizlet.review.application.service;

import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.review.application.dto.DueReviewsResponse;
import com.example.quizlet.review.application.dto.EnrollmentResponse;
import com.example.quizlet.review.application.dto.ReviewCard;
import com.example.quizlet.review.application.dto.ReviewRequest;
import com.example.quizlet.review.application.dto.ReviewResponse;
import com.example.quizlet.review.application.dto.SavedReviewResponse;
import com.example.quizlet.review.application.port.out.ReviewCardReader;
import com.example.quizlet.review.application.port.out.UserCardProgressStore;
import com.example.quizlet.review.domain.model.ReviewQuality;
import com.example.quizlet.review.domain.model.ReviewStatus;
import com.example.quizlet.review.domain.model.SrsSchedule;
import com.example.quizlet.review.domain.model.UserCardProgress;
import com.example.quizlet.review.domain.service.ReviewSchedulingPolicy;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ReviewServiceImpl}: due-queue batching, save/enroll
 * idempotency, visibility guards, SM-2 application and queue removal.
 */
@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    private static final Long USER_ID = 7L;
    private static final Long DECK_ID = 3L;

    @Mock
    private UserCardProgressStore progressStore;
    @Mock
    private ReviewCardReader cardReader;
    @Mock
    private DeckAccessPort deckAccessPort;
    @Mock
    private ReviewSchedulingPolicy schedulingPolicy;

    @InjectMocks
    private ReviewServiceImpl service;

    // ---- fixtures ----

    private ReviewCard card(long cardId, long deckId) {
        return new ReviewCard(cardId, deckId, "term", "definition", null);
    }

    private UserCardProgress progressRow(long cardId, Instant dueAt) {
        return UserCardProgress.builder()
                .userId(USER_ID).cardId(cardId)
                .status(ReviewStatus.NEW)
                .nextReviewDate(dueAt)
                .build();
    }

    private DeckView deckView(long deckId, long... cardIds) {
        List<DeckView.DeckCard> cards = java.util.Arrays.stream(cardIds)
                .mapToObj(id -> new DeckView.DeckCard(id, "t", "d", null))
                .toList();
        return new DeckView(deckId, cards);
    }

    private void stubVisible(long cardId, long deckId) {
        when(cardReader.findById(cardId)).thenReturn(Optional.of(card(cardId, deckId)));
        when(deckAccessPort.loadViewableDeck(deckId, USER_ID))
                .thenReturn(deckView(deckId, cardId));
    }

    // ---- due queue ----

    @Test
    @DisplayName("getDueReviews: batch clamped to [1, 100]")
    void dueBatchClamped() {
        service.getDueReviews(USER_ID, 0);
        verify(progressStore).findDue(eq(USER_ID), any(Instant.class), eq(1));

        service.getDueReviews(USER_ID, 500);
        verify(progressStore).findDue(eq(USER_ID), any(Instant.class), eq(100));
    }

    @Test
    @DisplayName("getDueReviews: maps progress rows with their card snapshots")
    void dueMapsCards() {
        Instant now = Instant.now();
        when(progressStore.findDue(eq(USER_ID), any(Instant.class), anyInt()))
                .thenReturn(List.of(progressRow(1L, now), progressRow(2L, now)));
        when(cardReader.findAllByIdIn(List.of(1L, 2L)))
                .thenReturn(List.of(card(1L, DECK_ID), card(2L, DECK_ID)));

        DueReviewsResponse response = service.getDueReviews(USER_ID, 20);

        assertThat(response.dueCount()).isEqualTo(2);
        assertThat(response.items())
                .extracting(DueReviewsResponse.ReviewItemResponse::cardId)
                .containsExactly(1L, 2L);
        assertThat(response.items().get(0).term()).isEqualTo("term");
    }

    // ---- save (single card) ----

    @Test
    @DisplayName("saveToReviewList: new card → saved=true, row persisted due-now")
    void saveNewCard() {
        stubVisible(5L, DECK_ID);
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.empty());
        when(progressStore.save(any(UserCardProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SavedReviewResponse response = service.saveToReviewList(5L, USER_ID);

        assertThat(response.saved()).isTrue();
        ArgumentCaptor<UserCardProgress> captor = ArgumentCaptor.forClass(UserCardProgress.class);
        verify(progressStore).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ReviewStatus.NEW);
        assertThat(captor.getValue().isDue(Instant.now())).isTrue();
    }

    @Test
    @DisplayName("saveToReviewList: already queued → saved=false, schedule untouched, no save")
    void saveExistingCardIdempotent() {
        stubVisible(5L, DECK_ID);
        UserCardProgress existing = UserCardProgress.builder()
                .id(9L).userId(USER_ID).cardId(5L)
                .status(ReviewStatus.REVIEW)
                .intervalDays(6)
                .nextReviewDate(Instant.now().plusSeconds(86400))
                .build();
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.of(existing));

        SavedReviewResponse response = service.saveToReviewList(5L, USER_ID);

        assertThat(response.saved()).isFalse();
        assertThat(response.nextReviewDate()).isEqualTo(existing.getNextReviewDate());
        verify(progressStore, never()).save(any(UserCardProgress.class));
    }

    @Test
    @DisplayName("saveToReviewList: card does not exist → 404")
    void saveUnknownCard404() {
        when(cardReader.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.saveToReviewList(99L, USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- submit review ----

    @Test
    @DisplayName("submitReview: policy computes schedule, aggregate applied and saved")
    void submitAppliesPolicyAndSaves() {
        stubVisible(5L, DECK_ID);
        UserCardProgress existing = UserCardProgress.builder()
                .id(9L).userId(USER_ID).cardId(5L)
                .status(ReviewStatus.REVIEW)
                .intervalDays(6)
                .repetition(2)
                .easeFactor(2.5)
                .nextReviewDate(Instant.now())
                .build();
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.of(existing));

        Instant next = Instant.now().plusSeconds(3 * 86400);
        SrsSchedule schedule = new SrsSchedule(15, 3, 2.5, next, ReviewStatus.REVIEW);
        when(schedulingPolicy.scheduleNext(eq(existing), eq(ReviewQuality.GOOD), any(Instant.class)))
                .thenReturn(schedule);

        ReviewResponse response = service.submitReview(5L, new ReviewRequest(3), USER_ID);

        assertThat(response.status()).isEqualTo(ReviewStatus.REVIEW);
        assertThat(response.intervalDays()).isEqualTo(15);
        assertThat(response.nextReviewDate()).isEqualTo(next);
        verify(progressStore).save(existing); // same instance mutated via applySchedule
    }

    @Test
    @DisplayName("submitReview: first review creates the progress row")
    void submitCreatesRowOnFirstReview() {
        stubVisible(5L, DECK_ID);
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.empty());
        when(schedulingPolicy.scheduleNext(any(UserCardProgress.class),
                eq(ReviewQuality.AGAIN), any(Instant.class)))
                .thenReturn(new SrsSchedule(0, 0, 2.3, Instant.now(), ReviewStatus.LEARNING));

        ReviewResponse response = service.submitReview(5L, new ReviewRequest(1), USER_ID);

        assertThat(response.status()).isEqualTo(ReviewStatus.LEARNING);
        ArgumentCaptor<UserCardProgress> captor = ArgumentCaptor.forClass(UserCardProgress.class);
        verify(progressStore).save(captor.capture());
        assertThat(captor.getValue().getCardId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("submitReview: invalid quality (5) → IllegalArgumentException (400)")
    void submitRejectsInvalidQuality() {
        stubVisible(5L, DECK_ID);
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submitReview(5L, new ReviewRequest(5), USER_ID))
                .isInstanceOf(IllegalArgumentException.class);
        verify(progressStore, never()).save(any(UserCardProgress.class));
    }

    // ---- deck enrollment ----

    @Test
    @DisplayName("enrollDeck: skips already-enqueued cards, reports exact counts")
    void enrollDeckSkipsEnqueued() {
        when(deckAccessPort.loadViewableDeck(DECK_ID, USER_ID)).thenReturn(deckView(DECK_ID, 1L, 2L, 3L));
        when(progressStore.findByUserIdAndCardIdIn(USER_ID, List.of(1L, 2L, 3L)))
                .thenReturn(List.of(progressRow(2L, Instant.now())));
        when(progressStore.saveAll(anyList()))
                .thenAnswer(inv -> inv.getArgument(0));

        EnrollmentResponse response = service.enrollDeck(DECK_ID, USER_ID);

        assertThat(response.totalCards()).isEqualTo(3);
        assertThat(response.alreadyEnrolled()).isEqualTo(1);
        assertThat(response.newlyEnrolled()).isEqualTo(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UserCardProgress>> captor = ArgumentCaptor.forClass(List.class);
        verify(progressStore).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(UserCardProgress::getCardId)
                .containsExactly(1L, 3L);
    }

    @Test
    @DisplayName("enrollDeck: empty deck → zero counts, no store writes")
    void enrollDeckEmpty() {
        when(deckAccessPort.loadViewableDeck(DECK_ID, USER_ID)).thenReturn(deckView(DECK_ID));

        EnrollmentResponse response = service.enrollDeck(DECK_ID, USER_ID);

        assertThat(response.totalCards()).isZero();
        assertThat(response.newlyEnrolled()).isZero();
        verify(progressStore, never()).saveAll(anyList());
    }

    // ---- removal ----

    @Test
    @DisplayName("removeFromReviewList: queued card → deleted")
    void removeQueuedCard() {
        stubVisible(5L, DECK_ID);
        UserCardProgress existing = progressRow(5L, Instant.now());
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.of(existing));

        service.removeFromReviewList(5L, USER_ID);

        verify(progressStore).delete(existing);
    }

    @Test
    @DisplayName("removeFromReviewList: not queued → no-op (idempotent)")
    void removeNotQueuedNoOp() {
        stubVisible(5L, DECK_ID);
        when(progressStore.findByUserIdAndCardId(USER_ID, 5L)).thenReturn(Optional.empty());

        service.removeFromReviewList(5L, USER_ID);

        verify(progressStore, never()).delete(any(UserCardProgress.class));
    }

    // ---- visibility guard ----

    @Test
    @DisplayName("getVisibleCard: card exists but deck not viewable → port's 404 propagates")
    void cardInHiddenDeckRejected() {
        when(cardReader.findById(5L)).thenReturn(Optional.of(card(5L, DECK_ID)));
        when(deckAccessPort.loadViewableDeck(DECK_ID, USER_ID))
                .thenThrow(new ResourceNotFoundException("Deck", DECK_ID));

        assertThatThrownBy(() -> service.saveToReviewList(5L, USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(progressStore, never()).save(any(UserCardProgress.class));
    }

    // ---- saved ids ----

    @Test
    @DisplayName("savedCardIds: delegates to the store (all queued cards, any state)")
    void savedCardIdsDelegate() {
        when(progressStore.findSavedCardIds(USER_ID)).thenReturn(List.of(1L, 2L));
        assertThat(service.savedCardIds(USER_ID)).containsExactly(1L, 2L);
    }
}
