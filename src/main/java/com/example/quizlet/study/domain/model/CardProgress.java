package com.example.quizlet.study.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Per-user learning progress for a single card (study context aggregate).
 * One row per (user, card); a missing row means the card is implicitly NOT_LEARNED.
 *
 * State machine (streak-based mastery):
 *  - correct #1  -> STILL_LEARNING (streak 1)
 *  - correct #2  -> MASTERED       (streak 2)
 *  - wrong       -> streak 0; MASTERED demotes to STILL_LEARNING, otherwise stays
 *
 * Pure domain model — persistence maps this to {@code CardProgressEntity}
 * (unique constraint on user_id + card_id).
 */
@Getter
@Builder
public class CardProgress {

    /** Consecutive correct answers needed to reach MASTERED. */
    public static final int MASTERY_THRESHOLD = 2;

    private Long id;

    private final Long userId;

    private final Long cardId;

    @Builder.Default
    private WordState state = WordState.NOT_LEARNED;

    @Builder.Default
    private int consecutiveCorrect = 0;

    @Builder.Default
    private boolean starred = false;

    private Instant updatedAt;

    /** User answered this card correctly. */
    public void recordCorrect() {
        consecutiveCorrect++;
        switch (state) {
            case NOT_LEARNED -> state = WordState.STILL_LEARNING;
            case STILL_LEARNING -> {
                if (consecutiveCorrect >= MASTERY_THRESHOLD) {
                    state = WordState.MASTERED;
                }
            }
            case MASTERED -> { /* stays mastered */ }
        }
    }

    /** User answered this card incorrectly. */
    public void recordIncorrect() {
        consecutiveCorrect = 0;
        if (state == WordState.MASTERED) {
            state = WordState.STILL_LEARNING;
        }
    }

    public void toggleStar() {
        starred = !starred;
    }

    /** Row for a card the user answers for the first time (implicit NOT_LEARNED until now). */
    public static CardProgress start(Long userId, Long cardId) {
        return CardProgress.builder()
                .userId(userId)
                .cardId(cardId)
                .build();
    }
}
