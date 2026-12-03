package com.example.quizlet.study.domain.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * One recorded answer by a user during study (append-only history). Powers
 * review lists ("my mistakes in deck X") and future SRS scheduling.
 *
 * Pure domain model — persistence maps this to {@code StudyAttemptEntity}
 * (deck denormalized for fast per-deck history queries).
 */
@Getter
@Builder
public class StudyAttempt {

    private final Long id;

    private final Long userId;

    private final Long cardId;

    /** Denormalized for fast per-deck history queries. */
    private final Long deckId;

    private final StudyMode mode;

    private final boolean correct;

    /** Which option the user picked (MCQ). Null = skipped. */
    private final Long selectedCardId;

    private final Instant answeredAt;

    /** Records one answer at the given instant. */
    public static StudyAttempt record(Long userId, Long cardId, Long deckId,
                                      StudyMode mode, boolean correct, Long selectedCardId, Instant now) {
        return StudyAttempt.builder()
                .userId(userId)
                .cardId(cardId)
                .deckId(deckId)
                .mode(mode)
                .correct(correct)
                .selectedCardId(selectedCardId)
                .answeredAt(now)
                .build();
    }
}
