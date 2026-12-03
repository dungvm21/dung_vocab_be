package com.example.quizlet.review.application.port.in;

import com.example.quizlet.review.application.dto.DueReviewsResponse;
import com.example.quizlet.review.application.dto.EnrollmentResponse;
import com.example.quizlet.review.application.dto.ReviewRequest;
import com.example.quizlet.review.application.dto.ReviewResponse;
import com.example.quizlet.review.application.dto.SavedReviewResponse;

import java.util.List;

/**
 * SRS review use cases (per-user review queue + schedule computation).
 */
public interface ReviewService {

    /** Cards due for review right now for the caller, oldest due first. */
    DueReviewsResponse getDueReviews(Long userId, int limit);

    /** Records one review and reschedules the card via the SRS policy. */
    ReviewResponse submitReview(Long cardId, ReviewRequest request, Long userId);

    /** Adds one card to the caller's review queue, due immediately. Idempotent. */
    SavedReviewResponse saveToReviewList(Long cardId, Long userId);

    /** Enrolls every card of a deck into the review queue (due immediately). Idempotent per card. */
    EnrollmentResponse enrollDeck(Long deckId, Long userId);

    /** Removes a card from the caller's review queue. No-op if not enqueued. */
    void removeFromReviewList(Long cardId, Long userId);

    /** IDs of all cards in the caller's review queue (any schedule state). */
    List<Long> savedCardIds(Long userId);
}
