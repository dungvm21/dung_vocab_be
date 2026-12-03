package com.example.quizlet.study.application.service;

import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import com.example.quizlet.study.application.dto.CardProgressResponse;
import com.example.quizlet.study.application.dto.QuizResponse;
import com.example.quizlet.study.application.dto.StudyAnswerRequest;
import com.example.quizlet.study.application.dto.StudyAnswerResponse;
import com.example.quizlet.study.application.dto.StudyCard;
import com.example.quizlet.study.application.port.out.CardProgressStore;
import com.example.quizlet.study.application.port.out.StudyAttemptStore;
import com.example.quizlet.study.application.port.out.StudyCardReader;
import com.example.quizlet.study.domain.model.CardProgress;
import com.example.quizlet.study.domain.model.StudyAttempt;
import com.example.quizlet.study.domain.model.StudyMode;
import com.example.quizlet.study.domain.model.WordState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link StudyServiceImpl} (MCQ study engine).
 * Collaboration boundaries (ports) are mocked; real domain models are
 * built via Lombok builders.
 */
@ExtendWith(MockitoExtension.class)
class StudyServiceImplTest {

    private static final long USER_ID = 9L;
    private static final long DECK_ID = 2L;

    @Mock
    private DeckAccessPort deckAccessPort;
    @Mock
    private StudyCardReader cardReader;
    @Mock
    private CardProgressStore cardProgressStore;
    @Mock
    private StudyAttemptStore studyAttemptStore;

    @InjectMocks
    private StudyServiceImpl studyService;

    // ---- fixtures ----

    private DeckView.DeckCard card(long id, String term, String definition) {
        return new DeckView.DeckCard(id, term, definition, null);
    }

    private DeckView deckWithCards(DeckView.DeckCard... cards) {
        return new DeckView(DECK_ID, List.of(cards));
    }

    private StudyCard studyCard(long id) {
        return new StudyCard(id, DECK_ID, "term-" + id, "definition-" + id, null);
    }

    private CardProgress progressRow(long cardId, WordState state, int streak, boolean starred) {
        return CardProgress.builder()
                .userId(USER_ID)
                .cardId(cardId)
                .state(state)
                .consecutiveCorrect(streak)
                .starred(starred)
                .build();
    }

    private void stubDeck(DeckView deck) {
        when(deckAccessPort.loadViewableDeck(DECK_ID, USER_ID)).thenReturn(deck);
    }

    // ---- quiz generation ----

    @Test
    void generateQuiz_buildsQuestionsWithOptionsFromSameDeck() {
        DeckView deck = deckWithCards(
                card(1, "ambition", "hoài bão"),
                card(2, "alleviate", "làm dịu"),
                card(3, "permission", "cho phép"));
        stubDeck(deck);
        when(cardProgressStore.findByUserIdAndCardIdIn(USER_ID, List.of(1L, 2L, 3L)))
                .thenReturn(List.of());

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 10, null, null);

        assertThat(quiz.questions()).hasSize(3);
        assertThat(quiz.direction()).isEqualTo("DEFINITION_TO_TERM");
        for (QuizResponse.QuizQuestion question : quiz.questions()) {
            assertThat(question.options()).hasSize(3);
            assertThat(question.options())
                    .extracting(QuizResponse.QuizOption::cardId)
                    .containsExactlyInAnyOrder(1L, 2L, 3L);
            // the question's own card must be among the options (as the correct one)
            assertThat(question.options())
                    .extracting(QuizResponse.QuizOption::cardId)
                    .contains(question.cardId());
        }
    }

    @Test
    void generateQuiz_limitsQuestionsToRequestedCount() {
        DeckView deck = deckWithCards(
                card(1, "a", "da"), card(2, "b", "db"), card(3, "c", "dc"),
                card(4, "d", "dd"), card(5, "e", "de"));
        stubDeck(deck);
        when(cardProgressStore.findByUserIdAndCardIdIn(eq(USER_ID), any())).thenReturn(List.of());

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 2, null, null);

        assertThat(quiz.questions()).hasSize(2);
        assertThat(quiz.questions().get(0).options()).hasSize(4); // correct + 3 distractors
    }

    @Test
    void generateQuiz_filteredPoolEmpty_returnsNoQuestions() {
        DeckView deck = deckWithCards(card(1, "a", "da"));
        stubDeck(deck);
        // No progress rows → card implicitly NOT_LEARNED → MASTERED filter excludes it.
        when(cardProgressStore.findByUserIdAndCardIdIn(USER_ID, List.of(1L)))
                .thenReturn(List.of());

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 10, WordState.MASTERED, null);

        assertThat(quiz.questions()).isEmpty();
    }

    @Test
    void generateQuiz_appliesStateFilter() {
        DeckView deck = deckWithCards(
                card(1, "a", "da"), card(2, "b", "db"), card(3, "c", "dc"));
        stubDeck(deck);
        when(cardProgressStore.findByUserIdAndCardIdIn(eq(USER_ID), any()))
                .thenReturn(List.of(progressRow(1L, WordState.MASTERED, 2, false)));

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 10, WordState.NOT_LEARNED, null);

        assertThat(quiz.questions()).hasSize(2);
        assertThat(quiz.questions())
                .extracting(QuizResponse.QuizQuestion::cardId)
                .containsExactlyInAnyOrder(2L, 3L);
    }

    @Test
    void generateQuiz_appliesStarredFilter() {
        DeckView deck = deckWithCards(card(1, "a", "da"), card(2, "b", "db"));
        stubDeck(deck);
        when(cardProgressStore.findByUserIdAndCardIdIn(eq(USER_ID), any()))
                .thenReturn(List.of(progressRow(1L, WordState.STILL_LEARNING, 1, true)));

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 10, null, true);

        assertThat(quiz.questions()).hasSize(1);
        assertThat(quiz.questions().get(0).cardId()).isEqualTo(1L);
    }

    @Test
    void generateQuiz_deckWithoutCards_returnsEmptyQuestions() {
        stubDeck(deckWithCards());

        QuizResponse quiz = studyService.generateQuiz(DECK_ID, USER_ID, 10, null, null);

        assertThat(quiz.questions()).isEmpty();
    }

    // ---- answer grading ----

    @Test
    void answer_firstCorrectAnswer_createsSavesProgressAndLogsAttempt() {
        DeckView deck = deckWithCards(card(5, "ambition", "hoài bão"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(5L, DECK_ID)).thenReturn(Optional.of(studyCard(5L)));
        when(cardProgressStore.findByUserIdAndCardId(USER_ID, 5L))
                .thenReturn(Optional.empty());

        StudyAnswerResponse response = studyService.answer(
                DECK_ID, new StudyAnswerRequest(5L, 5L, null), USER_ID);

        assertThat(response.correct()).isTrue();
        assertThat(response.state()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(response.consecutiveCorrect()).isEqualTo(1);

        // regression guard: new progress rows MUST be explicitly saved
        // (transient entities are not dirty-checked)
        ArgumentCaptor<CardProgress> progressCaptor = ArgumentCaptor.forClass(CardProgress.class);
        verify(cardProgressStore).save(progressCaptor.capture());
        assertThat(progressCaptor.getValue().getState()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(progressCaptor.getValue().getConsecutiveCorrect()).isEqualTo(1);

        ArgumentCaptor<StudyAttempt> attemptCaptor = ArgumentCaptor.forClass(StudyAttempt.class);
        verify(studyAttemptStore).save(attemptCaptor.capture());
        StudyAttempt attempt = attemptCaptor.getValue();
        assertThat(attempt.isCorrect()).isTrue();
        assertThat(attempt.getCardId()).isEqualTo(5L);
        assertThat(attempt.getSelectedCardId()).isEqualTo(5L);
        assertThat(attempt.getMode()).isEqualTo(StudyMode.MULTIPLE_CHOICE);
    }

    @Test
    void answer_wrongAnswer_demotesMasteredCardAndResetsStreak() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(5L, DECK_ID)).thenReturn(Optional.of(studyCard(5L)));
        when(cardReader.findByIdAndDeckId(6L, DECK_ID)).thenReturn(Optional.of(studyCard(6L)));
        when(cardProgressStore.findByUserIdAndCardId(USER_ID, 5L))
                .thenReturn(Optional.of(progressRow(5L, WordState.MASTERED, 2, false)));

        StudyAnswerResponse response = studyService.answer(
                DECK_ID, new StudyAnswerRequest(5L, 6L, null), USER_ID);

        assertThat(response.correct()).isFalse();
        assertThat(response.state()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(response.consecutiveCorrect()).isZero();

        ArgumentCaptor<CardProgress> captor = ArgumentCaptor.forClass(CardProgress.class);
        verify(cardProgressStore).save(captor.capture());
        assertThat(captor.getValue().getState()).isEqualTo(WordState.STILL_LEARNING);
        assertThat(captor.getValue().getConsecutiveCorrect()).isZero();
    }

    @Test
    void answer_selectedCardOutsideDeck_countsAsIncorrect() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(5L, DECK_ID)).thenReturn(Optional.of(studyCard(5L)));
        when(cardReader.findByIdAndDeckId(999L, DECK_ID)).thenReturn(Optional.empty());
        when(cardProgressStore.findByUserIdAndCardId(USER_ID, 5L))
                .thenReturn(Optional.empty());

        StudyAnswerResponse response = studyService.answer(
                DECK_ID, new StudyAnswerRequest(5L, 999L, null), USER_ID);

        assertThat(response.correct()).isFalse();

        ArgumentCaptor<StudyAttempt> captor = ArgumentCaptor.forClass(StudyAttempt.class);
        verify(studyAttemptStore).save(captor.capture());
        assertThat(captor.getValue().getSelectedCardId()).isNull();
    }

    @Test
    void answer_cardNotInDeck_throwsNotFound() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(42L, DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studyService.answer(
                DECK_ID, new StudyAnswerRequest(42L, 42L, null), USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- progress ----

    @Test
    void progress_countsStatesAndComputesPercent() {
        DeckView deck = deckWithCards(
                card(1, "a", "da"), card(2, "b", "db"),
                card(3, "c", "dc"), card(4, "d", "dd"));
        stubDeck(deck);
        when(cardProgressStore.findByUserIdAndCardIdIn(eq(USER_ID), any())).thenReturn(List.of(
                progressRow(1L, WordState.MASTERED, 2, false),
                progressRow(2L, WordState.MASTERED, 2, false),
                progressRow(3L, WordState.STILL_LEARNING, 1, false)));

        var result = studyService.progress(DECK_ID, USER_ID);

        assertThat(result.total()).isEqualTo(4);
        assertThat(result.mastered()).isEqualTo(2);
        assertThat(result.stillLearning()).isEqualTo(1);
        assertThat(result.notLearned()).isEqualTo(1);
        assertThat(result.percent()).isEqualTo(50.0);
    }

    @Test
    void progress_emptyDeck_returnsZeros() {
        stubDeck(deckWithCards());

        var result = studyService.progress(DECK_ID, USER_ID);

        assertThat(result.total()).isZero();
        assertThat(result.mastered()).isZero();
        assertThat(result.notLearned()).isZero();
        assertThat(result.percent()).isZero();
    }

    // ---- star ----

    @Test
    void toggleStar_cardWithoutProgress_createsStarredRow() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(5L, DECK_ID)).thenReturn(Optional.of(studyCard(5L)));
        when(cardProgressStore.findByUserIdAndCardId(USER_ID, 5L))
                .thenReturn(Optional.empty());

        CardProgressResponse response = studyService.toggleStar(DECK_ID, 5L, USER_ID);

        assertThat(response.starred()).isTrue();
        assertThat(response.state()).isEqualTo(WordState.NOT_LEARNED.name());

        ArgumentCaptor<CardProgress> captor = ArgumentCaptor.forClass(CardProgress.class);
        verify(cardProgressStore).save(captor.capture());
        assertThat(captor.getValue().isStarred()).isTrue();
    }

    @Test
    void toggleStar_togglesExistingRowOff() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(5L, DECK_ID)).thenReturn(Optional.of(studyCard(5L)));
        when(cardProgressStore.findByUserIdAndCardId(USER_ID, 5L))
                .thenReturn(Optional.of(progressRow(5L, WordState.NOT_LEARNED, 0, true)));

        CardProgressResponse response = studyService.toggleStar(DECK_ID, 5L, USER_ID);

        assertThat(response.starred()).isFalse();
    }

    @Test
    void toggleStar_cardNotInDeck_throwsNotFound() {
        DeckView deck = deckWithCards(card(5, "a", "da"));
        stubDeck(deck);
        when(cardReader.findByIdAndDeckId(42L, DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studyService.toggleStar(DECK_ID, 42L, USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
