package com.example.quizlet.review.domain.model;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * SRS scheduling state for one card and one user (modified SuperMemo SM-2).
 * Independent of the MCQ study progress — the two learn modes share nothing.
 *
 * HOW the next schedule is computed lives in the
 * {@code review.domain.service.ReviewSchedulingPolicy} implementations
 * (strategy pattern); this aggregate is the state holder that applies it.
 *
 * Interval semantics:
 *  - interval_days = 0  → next review is minutes away (LEARNING retry cycle)
 *  - interval_days >= 1 → graduated to day-scale REVIEW
 *  - interval_days >= policy's mastery threshold (21) → MASTERED
 *
 * Pure domain model — persistence maps this to {@code UserCardProgressEntity}
 * (unique constraint on user_id + card_id, column {@code interval_days}).
 */
@Getter
@Setter
@Builder
public class UserCardProgress {

    private Long id;

    private final Long userId;

    private final Long cardId;

    /** Days until the next review. 0 = retry in minutes (learning cycle). */
    @Builder.Default
    private int intervalDays = 0;

    /** Consecutive successful (GOOD/EASY) reviews since the last lapse. */
    @Builder.Default
    private int repetition = 0;

    @Builder.Default
    private double easeFactor = 2.5;

    /** The card is due for review when this instant <= now. */
    private Instant nextReviewDate;

    @Builder.Default
    private ReviewStatus status = ReviewStatus.NEW;

    private Instant updatedAt;

    public boolean isDue(Instant now) {
        return !nextReviewDate.isAfter(now);
    }

    /** Applies a schedule computed by a {@code ReviewSchedulingPolicy}. */
    public void applySchedule(SrsSchedule schedule) {
        this.intervalDays = schedule.intervalDays();
        this.repetition = schedule.repetition();
        this.easeFactor = schedule.easeFactor();
        this.nextReviewDate = schedule.nextReviewDate();
        this.status = schedule.status();
    }

    /** Row for a card being saved/enrolled for the first time (due immediately). */
    public static UserCardProgress enroll(Long userId, Long cardId, Instant now) {
        return UserCardProgress.builder()
                .userId(userId)
                .cardId(cardId)
                .status(ReviewStatus.NEW)
                .nextReviewDate(now) // due immediately
                .build();
    }
}
