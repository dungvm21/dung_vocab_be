package com.example.quizlet.review.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the API→quality mapping (Anki-style 1–4).
 * Unknown scores throw; the controller layer validates range first,
 * so this is the domain's last line of defense.
 */
class ReviewQualityTest {

    @Test
    @DisplayName("fromScore: 1..4 map to AGAIN/HARD/GOOD/EASY")
    void mapsAllScores() {
        assertThat(ReviewQuality.fromScore(1)).isEqualTo(ReviewQuality.AGAIN);
        assertThat(ReviewQuality.fromScore(2)).isEqualTo(ReviewQuality.HARD);
        assertThat(ReviewQuality.fromScore(3)).isEqualTo(ReviewQuality.GOOD);
        assertThat(ReviewQuality.fromScore(4)).isEqualTo(ReviewQuality.EASY);
    }

    @Test
    @DisplayName("fromScore: scores carry their numeric value")
    void scoreRoundTrip() {
        for (ReviewQuality quality : ReviewQuality.values()) {
            assertThat(ReviewQuality.fromScore(quality.getScore())).isEqualTo(quality);
        }
    }

    @Test
    @DisplayName("fromScore: 0, 5, negatives throw IllegalArgumentException")
    void rejectsUnknownScores() {
        assertThatThrownBy(() -> ReviewQuality.fromScore(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReviewQuality.fromScore(5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReviewQuality.fromScore(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
