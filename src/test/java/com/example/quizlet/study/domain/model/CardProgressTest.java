package com.example.quizlet.study.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the MCQ learning state machine:
 * NOT_LEARNED → STILL_LEARNING → MASTERED, wrong answers reset the streak
 * and demote MASTERED. Mastery needs {@code MASTERY_THRESHOLD} consecutive correct.
 */
class CardProgressTest {

    private CardProgress freshRow() {
        return CardProgress.start(7L, 42L);
    }

    private CardProgress rowIn(WordState state, int streak) {
        return CardProgress.builder()
                .userId(7L).cardId(42L)
                .state(state).consecutiveCorrect(streak)
                .build();
    }

    // ---- creation ----

    @Test
    @DisplayName("start: new row is NOT_LEARNED, streak 0, not starred")
    void startDefaults() {
        CardProgress progress = freshRow();
        assertThat(progress.getUserId()).isEqualTo(7L);
        assertThat(progress.getCardId()).isEqualTo(42L);
        assertThat(progress.getState()).isEqualTo(WordState.NOT_LEARNED);
        assertThat(progress.getConsecutiveCorrect()).isZero();
        assertThat(progress.isStarred()).isFalse();
    }

    // ---- correct answers ----

    @Test
    @DisplayName("correct #1: NOT_LEARNED → STILL_LEARNING, streak 1")
    void firstCorrectBecomesStillLearning() {
        CardProgress progress = freshRow();
        progress.recordCorrect();
        assertThat(progress.getState()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(progress.getConsecutiveCorrect()).isEqualTo(1);
    }

    @Test
    @DisplayName("correct #2: STILL_LEARNING → MASTERED at threshold")
    void secondCorrectMasters() {
        CardProgress progress = rowIn(WordState.STILL_LEARNING, 1);
        progress.recordCorrect();
        assertThat(progress.getState()).isEqualTo(WordState.MASTERED);
        assertThat(progress.getConsecutiveCorrect()).isEqualTo(CardProgress.MASTERY_THRESHOLD);
    }

    @Test
    @DisplayName("correct on MASTERED: stays MASTERED, streak keeps growing")
    void correctKeepsMastered() {
        CardProgress progress = rowIn(WordState.MASTERED, 2);
        progress.recordCorrect();
        assertThat(progress.getState()).isEqualTo(WordState.MASTERED);
        assertThat(progress.getConsecutiveCorrect()).isEqualTo(3);
    }

    // ---- wrong answers ----

    @Test
    @DisplayName("wrong on STILL_LEARNING: streak resets, state stays")
    void wrongResetsStreak() {
        CardProgress progress = rowIn(WordState.STILL_LEARNING, 1);
        progress.recordIncorrect();
        assertThat(progress.getState()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(progress.getConsecutiveCorrect()).isZero();
    }

    @Test
    @DisplayName("wrong on MASTERED: demotes to STILL_LEARNING, streak 0")
    void wrongDemotesMastered() {
        CardProgress progress = rowIn(WordState.MASTERED, 5);
        progress.recordIncorrect();
        assertThat(progress.getState()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(progress.getConsecutiveCorrect()).isZero();
    }

    @Test
    @DisplayName("wrong on NOT_LEARNED: stays NOT_LEARNED, streak 0")
    void wrongKeepsNotLearned() {
        CardProgress progress = freshRow();
        progress.recordIncorrect();
        assertThat(progress.getState()).isEqualTo(WordState.NOT_LEARNED);
        assertThat(progress.getConsecutiveCorrect()).isZero();
    }

    // ---- recovery path ----

    @Test
    @DisplayName("demoted card needs the full threshold again to re-master")
    void demotedThenTwoCorrectsRemasters() {
        CardProgress progress = rowIn(WordState.MASTERED, 2);
        progress.recordIncorrect();            // demoted
        progress.recordCorrect();              // streak 1
        assertThat(progress.getState()).isEqualTo(WordState.STILL_LEARNING);
        progress.recordCorrect();              // streak 2 → MASTERED again
        assertThat(progress.getState()).isEqualTo(WordState.MASTERED);
    }

    // ---- star ----

    @Test
    @DisplayName("toggleStar: flips the flag both ways, independent of state")
    void toggleStarFlips() {
        CardProgress progress = freshRow();
        progress.toggleStar();
        assertThat(progress.isStarred()).isTrue();
        progress.toggleStar();
        assertThat(progress.isStarred()).isFalse();
    }
}
