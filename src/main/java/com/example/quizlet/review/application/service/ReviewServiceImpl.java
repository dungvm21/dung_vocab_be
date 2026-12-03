package com.example.quizlet.review.application.service;

import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.review.application.dto.DueReviewsResponse;
import com.example.quizlet.review.application.dto.EnrollmentResponse;
import com.example.quizlet.review.application.dto.ReviewCard;
import com.example.quizlet.review.application.dto.ReviewRequest;
import com.example.quizlet.review.application.dto.ReviewResponse;
import com.example.quizlet.review.application.dto.SavedReviewResponse;
import com.example.quizlet.review.application.port.in.ReviewService;
import com.example.quizlet.review.application.port.out.ReviewCardReader;
import com.example.quizlet.review.application.port.out.UserCardProgressStore;
import com.example.quizlet.review.domain.model.ReviewQuality;
import com.example.quizlet.review.domain.model.UserCardProgress;
import com.example.quizlet.review.domain.service.ReviewSchedulingPolicy;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of the {@link ReviewService} use cases: manages the per-user
 * review queue (single card or whole-deck enrollment) and delegates schedule
 * computation to the configured {@link ReviewSchedulingPolicy} (SM-2).
 */
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private static final int MAX_DUE_BATCH = 100;

    private final UserCardProgressStore progressStore;
    private final ReviewCardReader cardReader;
    private final DeckAccessPort deckAccessPort;
    private final ReviewSchedulingPolicy schedulingPolicy;

    /** Cards due for review right now for the caller, oldest due first. */
    @Override
    @Transactional(readOnly = true)
    public DueReviewsResponse getDueReviews(Long userId, int limit) {
        Instant now = Instant.now();
        int batch = Math.min(Math.max(limit, 1), MAX_DUE_BATCH);
        List<UserCardProgress> due = progressStore.findDue(userId, now, batch);

        Map<Long, ReviewCard> cardById = cardReader
                .findAllByIdIn(due.stream().map(UserCardProgress::getCardId).toList()).stream()
                .collect(Collectors.toMap(ReviewCard::cardId, Function.identity()));

        List<DueReviewsResponse.ReviewItemResponse> items = due.stream()
                .map(progress -> DueReviewsResponse.ReviewItemResponse.from(
                        progress, cardById.get(progress.getCardId())))
                .toList();
        return DueReviewsResponse.of(items, now);
    }

    /**
     * Records one review and reschedules the card via the SRS policy.
     * First review of a card creates its progress row (status NEW).
     */
    @Override
    @Transactional
    public ReviewResponse submitReview(Long cardId, ReviewRequest request, Long userId) {
        ReviewCard card = getVisibleCard(cardId, userId);

        UserCardProgress progress = progressStore
                .findByUserIdAndCardId(userId, cardId)
                .orElseGet(() -> UserCardProgress.builder()
                        .userId(userId)
                        .cardId(cardId)
                        .build());

        ReviewQuality quality = ReviewQuality.fromScore(request.quality());
        var schedule = schedulingPolicy.scheduleNext(progress, quality, Instant.now());
        progress.applySchedule(schedule);
        // Newly built rows must be persisted explicitly (no dirty checking outside JPA).
        progressStore.save(progress);

        return ReviewResponse.from(progress, quality.getScore());
    }

    // ---- Review queue enrollment ----

    /**
     * Adds one card to the caller's review queue, due immediately.
     * Idempotent: saving an already-enqueued card returns saved=false, untouched schedule.
     */
    @Override
    @Transactional
    public SavedReviewResponse saveToReviewList(Long cardId, Long userId) {
        ReviewCard card = getVisibleCard(cardId, userId);

        return progressStore.findByUserIdAndCardId(userId, cardId)
                .<SavedReviewResponse>map(progress -> SavedReviewResponse.of(progress, false))
                .orElseGet(() -> {
                    UserCardProgress progress = progressStore.save(enrollRow(userId, cardId));
                    return SavedReviewResponse.of(progress, true);
                });
    }

    /**
     * Enrolls every card of a deck into the review queue (due immediately).
     * Idempotent per card. Works on public decks too — the queue is personal.
     */
    @Override
    @Transactional
    public EnrollmentResponse enrollDeck(Long deckId, Long userId) {
        DeckView deck = deckAccessPort.loadViewableDeck(deckId, userId);
        List<Long> cardIds = deck.cards().stream().map(DeckView.DeckCard::cardId).toList();
        if (cardIds.isEmpty()) {
            return new EnrollmentResponse(deckId, 0, 0, 0);
        }

        Set<Long> enrolled = new HashSet<>();
        progressStore.findByUserIdAndCardIdIn(userId, cardIds)
                .forEach(p -> enrolled.add(p.getCardId()));

        List<UserCardProgress> newRows = cardIds.stream()
                .filter(cardId -> !enrolled.contains(cardId))
                .map(cardId -> enrollRow(userId, cardId))
                .toList();
        progressStore.saveAll(newRows);

        return new EnrollmentResponse(deckId, cardIds.size(), newRows.size(), enrolled.size());
    }

    /**
     * Removes a card from the caller's review queue (SRS state only —
     * the MCQ card_progress record is untouched). No-op if not enqueued.
     */
    @Override
    @Transactional
    public void removeFromReviewList(Long cardId, Long userId) {
        getVisibleCard(cardId, userId);
        progressStore.findByUserIdAndCardId(userId, cardId)
                .ifPresent(progressStore::delete);
    }

    /** IDs of all cards in the caller's review queue — lets the client restore UI state on reload. */
    @Override
    @Transactional(readOnly = true)
    public List<Long> savedCardIds(Long userId) {
        return progressStore.findSavedCardIds(userId);
    }

    // ---- Helpers ----

    /** Card must exist AND live in a deck the caller can view. */
    private ReviewCard getVisibleCard(Long cardId, Long userId) {
        ReviewCard card = cardReader.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", cardId));
        deckAccessPort.loadViewableDeck(card.deckId(), userId);
        return card;
    }

    private UserCardProgress enrollRow(Long userId, Long cardId) {
        return UserCardProgress.enroll(userId, cardId, Instant.now());
    }
}
