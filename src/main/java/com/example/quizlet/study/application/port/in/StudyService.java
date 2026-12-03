package com.example.quizlet.study.application.port.in;

import com.example.quizlet.study.application.dto.CardProgressResponse;
import com.example.quizlet.study.application.dto.DeckProgressResponse;
import com.example.quizlet.study.application.dto.QuizResponse;
import com.example.quizlet.study.application.dto.StudyAnswerRequest;
import com.example.quizlet.study.application.dto.StudyAnswerResponse;
import com.example.quizlet.study.domain.model.WordState;

/**
 * Study use cases (multiple-choice learning). All progress is per user.
 */
public interface StudyService {

    /** Builds a multiple-choice quiz from a deck the caller can view. */
    QuizResponse generateQuiz(Long deckId, Long userId, int count, WordState stateFilter, Boolean starredFilter);

    /** Grades one answer, advances the state machine, persists progress + attempt history. */
    StudyAnswerResponse answer(Long deckId, StudyAnswerRequest request, Long userId);

    /** Aggregated progress over one deck for the caller. */
    DeckProgressResponse progress(Long deckId, Long userId);

    /** Toggles the caller's starred flag on a card (works on public decks too). */
    CardProgressResponse toggleStar(Long deckId, Long cardId, Long userId);
}
