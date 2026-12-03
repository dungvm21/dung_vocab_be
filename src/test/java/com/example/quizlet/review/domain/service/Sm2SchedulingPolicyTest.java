package com.example.quizlet.review.domain.service;

import com.example.quizlet.review.domain.model.ReviewQuality;
import com.example.quizlet.review.domain.model.ReviewStatus;
import com.example.quizlet.review.domain.model.SrsSchedule;
import com.example.quizlet.review.domain.model.UserCardProgress;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Schedule matrix for the SM-2 policy — pins the exact algorithm constants
 * (ease 2.5, clamp 1.3–2.8, cap 365, mastery ≥ 21d, relearn 10min,
 * HARD ×1.2, EASY ×1.3) so refactors cannot silently change behavior.
 */
class Sm2SchedulingPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");

    private final Sm2SchedulingPolicy policy = new Sm2SchedulingPolicy();

    private UserCardProgress progress(int intervalDays, int repetition, double ease, ReviewStatus status) {
        return UserCardProgress.builder()
                .userId(1L).cardId(2L)
                .intervalDays(intervalDays)
                .repetition(repetition)
                .easeFactor(ease)
                .nextReviewDate(NOW)
                .status(status)
                .build();
    }

    // ---- AGAIN (lapse) ----

    @Test
    @DisplayName("AGAIN: relearn in 10 minutes, repetition 0, ease −0.20, LEARNING")
    void againLapsesToRelearn() {
        SrsSchedule s = policy.scheduleNext(progress(10, 3, 2.5, ReviewStatus.REVIEW), ReviewQuality.AGAIN, NOW);

        assertThat(s.intervalDays()).isZero();
        assertThat(s.repetition()).isZero();
        assertThat(s.easeFactor()).isEqualTo(2.30, within(1e-9));
        assertThat(s.nextReviewDate()).isEqualTo(NOW.plus(10, ChronoUnit.MINUTES));
        assertThat(s.status()).isEqualTo(ReviewStatus.LEARNING);
    }

    @Test
    @DisplayName("AGAIN: ease never drops below MIN_EASE 1.3")
    void againClampsEaseAtFloor() {
        SrsSchedule s = policy.scheduleNext(progress(5, 1, 1.35, ReviewStatus.REVIEW), ReviewQuality.AGAIN, NOW);
        assertThat(s.easeFactor()).isEqualTo(Sm2SchedulingPolicy.MIN_EASE, within(1e-9));
    }

    // ---- HARD ----

    @Test
    @DisplayName("HARD on NEW card: short relearn cycle, repetition kept, ease −0.15")
    void hardOnNewCardRelearns() {
        SrsSchedule s = policy.scheduleNext(progress(0, 0, 2.5, ReviewStatus.NEW), ReviewQuality.HARD, NOW);

        assertThat(s.intervalDays()).isZero();
        assertThat(s.repetition()).isZero();
        assertThat(s.easeFactor()).isEqualTo(2.35, within(1e-9));
        assertThat(s.nextReviewDate()).isEqualTo(NOW.plus(10, ChronoUnit.MINUTES));
        assertThat(s.status()).isEqualTo(ReviewStatus.LEARNING);
    }

    @Test
    @DisplayName("HARD graduated: interval ×1.2 (rounded), status by threshold")
    void hardGraduatedGrowsSlowly() {
        SrsSchedule s = policy.scheduleNext(progress(10, 2, 2.5, ReviewStatus.REVIEW), ReviewQuality.HARD, NOW);

        assertThat(s.intervalDays()).isEqualTo(12); // round(10 × 1.2)
        assertThat(s.repetition()).isEqualTo(2);
        assertThat(s.easeFactor()).isEqualTo(2.35, within(1e-9));
        assertThat(s.nextReviewDate()).isEqualTo(NOW.plus(12, ChronoUnit.DAYS));
        assertThat(s.status()).isEqualTo(ReviewStatus.REVIEW);
    }

    @Test
    @DisplayName("HARD interval reaches ≥21d → MASTERED")
    void hardReachesMastery() {
        SrsSchedule s = policy.scheduleNext(progress(18, 4, 2.5, ReviewStatus.REVIEW), ReviewQuality.HARD, NOW);
        assertThat(s.intervalDays()).isEqualTo(22); // round(18 × 1.2) → 22 ≥ 21
        assertThat(s.status()).isEqualTo(ReviewStatus.MASTERED);
    }

    // ---- GOOD ----

    @Test
    @DisplayName("GOOD first success: 1 day, repetition 1, ease unchanged, REVIEW")
    void goodFirstSuccess() {
        SrsSchedule s = policy.scheduleNext(progress(0, 0, 2.5, ReviewStatus.NEW), ReviewQuality.GOOD, NOW);

        assertThat(s.intervalDays()).isEqualTo(1);
        assertThat(s.repetition()).isEqualTo(1);
        assertThat(s.easeFactor()).isEqualTo(2.5, within(1e-9));
        assertThat(s.nextReviewDate()).isEqualTo(NOW.plus(1, ChronoUnit.DAYS));
        assertThat(s.status()).isEqualTo(ReviewStatus.REVIEW);
    }

    @Test
    @DisplayName("GOOD subsequent: interval × easeFactor")
    void goodSubsequentMultipliesByEase() {
        SrsSchedule s = policy.scheduleNext(progress(6, 2, 2.5, ReviewStatus.REVIEW), ReviewQuality.GOOD, NOW);
        assertThat(s.intervalDays()).isEqualTo(15); // round(6 × 2.5)
        assertThat(s.repetition()).isEqualTo(3);
        assertThat(s.status()).isEqualTo(ReviewStatus.REVIEW);
    }

    // ---- EASY ----

    @Test
    @DisplayName("EASY first success: 3-day jump, ease +0.10")
    void easyFirstSuccess() {
        SrsSchedule s = policy.scheduleNext(progress(0, 0, 2.5, ReviewStatus.NEW), ReviewQuality.EASY, NOW);

        assertThat(s.intervalDays()).isEqualTo(3);
        assertThat(s.repetition()).isEqualTo(1);
        assertThat(s.easeFactor()).isEqualTo(2.60, within(1e-9));
        assertThat(s.nextReviewDate()).isEqualTo(NOW.plus(3, ChronoUnit.DAYS));
    }

    @Test
    @DisplayName("EASY subsequent: interval × ease × 1.3")
    void easySubsequentAddsBonus() {
        SrsSchedule s = policy.scheduleNext(progress(4, 2, 2.0, ReviewStatus.REVIEW), ReviewQuality.EASY, NOW);
        assertThat(s.intervalDays()).isEqualTo(10); // round(4 × 2.0 × 1.3) = round(10.4) = 10
        assertThat(s.easeFactor()).isEqualTo(2.10, within(1e-9));
    }

    @Test
    @DisplayName("EASY: ease never exceeds MAX_EASE 2.8")
    void easyClampsEaseAtCeiling() {
        SrsSchedule s = policy.scheduleNext(progress(4, 2, 2.75, ReviewStatus.REVIEW), ReviewQuality.EASY, NOW);
        assertThat(s.easeFactor()).isEqualTo(Sm2SchedulingPolicy.MAX_EASE, within(1e-9));
    }

    // ---- caps & thresholds ----

    @Test
    @DisplayName("Interval capped at 365 days")
    void intervalCappedAtMax() {
        SrsSchedule s = policy.scheduleNext(progress(300, 9, 2.8, ReviewStatus.REVIEW), ReviewQuality.GOOD, NOW);
        assertThat(s.intervalDays()).isEqualTo(Sm2SchedulingPolicy.MAX_INTERVAL_DAYS);
        assertThat(s.status()).isEqualTo(ReviewStatus.MASTERED);
    }

    @Test
    @DisplayName("Interval ≥ 21 ⇒ MASTERED; below ⇒ REVIEW")
    void masteryThreshold() {
        // round(8 × 2.5) = 20 < 21 → still REVIEW
        SrsSchedule below = policy.scheduleNext(progress(8, 2, 2.5, ReviewStatus.REVIEW), ReviewQuality.GOOD, NOW);
        assertThat(below.intervalDays()).isEqualTo(20);
        assertThat(below.status()).isEqualTo(ReviewStatus.REVIEW);

        // round(9 × 2.5) = round(22.5) = 23 ≥ 21 → MASTERED
        SrsSchedule at = policy.scheduleNext(progress(9, 2, 2.5, ReviewStatus.REVIEW), ReviewQuality.GOOD, NOW);
        assertThat(at.intervalDays()).isEqualTo(23);
        assertThat(at.status()).isEqualTo(ReviewStatus.MASTERED);
    }

    // ---- application ----

    @Test
    @DisplayName("applySchedule copies every field onto the aggregate")
    void applyScheduleMutatesAggregate() {
        UserCardProgress progress = progress(1, 1, 2.5, ReviewStatus.LEARNING);
        SrsSchedule s = new SrsSchedule(4, 2, 2.6, NOW.plus(4, ChronoUnit.DAYS), ReviewStatus.REVIEW);

        progress.applySchedule(s);

        assertThat(progress.getIntervalDays()).isEqualTo(4);
        assertThat(progress.getRepetition()).isEqualTo(2);
        assertThat(progress.getEaseFactor()).isEqualTo(2.6, within(1e-9));
        assertThat(progress.getNextReviewDate()).isEqualTo(NOW.plus(4, ChronoUnit.DAYS));
        assertThat(progress.getStatus()).isEqualTo(ReviewStatus.REVIEW);
    }

    @Test
    @DisplayName("enroll factory: NEW row due immediately")
    void enrollDueImmediately() {
        UserCardProgress enrolled = UserCardProgress.enroll(1L, 2L, NOW);
        assertThat(enrolled.getStatus()).isEqualTo(ReviewStatus.NEW);
        assertThat(enrolled.isDue(NOW)).isTrue();
        assertThat(enrolled.getIntervalDays()).isZero();
    }
}
