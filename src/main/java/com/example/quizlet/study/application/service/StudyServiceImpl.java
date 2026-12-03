package com.example.quizlet.study.application.service;

import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.study.application.dto.CardProgressResponse;
import com.example.quizlet.study.application.dto.DeckProgressResponse;
import com.example.quizlet.study.application.dto.QuizResponse;
import com.example.quizlet.study.application.dto.StudyAnswerRequest;
import com.example.quizlet.study.application.dto.StudyAnswerResponse;
import com.example.quizlet.study.application.dto.StudyCard;
import com.example.quizlet.study.application.port.in.StudyService;
import com.example.quizlet.study.application.port.out.CardProgressStore;
import com.example.quizlet.study.application.port.out.StudyAttemptStore;
import com.example.quizlet.study.application.port.out.StudyCardReader;
import com.example.quizlet.study.domain.model.CardProgress;
import com.example.quizlet.study.domain.model.StudyAttempt;
import com.example.quizlet.study.domain.model.StudyMode;
import com.example.quizlet.study.domain.model.WordState;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of the {@link StudyService} use cases: generates
 * multiple-choice quizzes, grades answers (server-side), applies the per-user
 * state machine (NOT_LEARNED → STILL_LEARNING → MASTERED, wrong = streak
 * reset), reports progress.
 */
@Service
@RequiredArgsConstructor
public class StudyServiceImpl implements StudyService {

    /** Correct option + distractors. */
    private static final int QUIZ_OPTION_COUNT = 4;
    private static final int MAX_QUIZ_QUESTIONS = 50;

    private final DeckAccessPort deckAccessPort;
    private final StudyCardReader cardReader;
    private final CardProgressStore cardProgressStore;
    private final StudyAttemptStore studyAttemptStore;
    private final Random random = new Random();

    // ---- Quiz generation ----

    /**
     * Builds a multiple-choice quiz from a deck the caller can view.
     * Optional filters narrow the question pool by learning state and/or starred flag.
     */
    @Override
    @Transactional(readOnly = true)
    public QuizResponse generateQuiz(Long deckId, Long userId, int count,
                                     WordState stateFilter, Boolean starredFilter) {
        DeckView deck = deckAccessPort.loadViewableDeck(deckId, userId);
        Map<Long, CardProgress> progressByCard = loadProgressMap(userId, deck);

        List<DeckView.DeckCard> pool = deck.cards().stream()
                .filter(card -> matchesFilters(card, progressByCard, stateFilter, starredFilter))
                .collect(Collectors.toCollection(ArrayList::new));
        if (pool.isEmpty()) {
            return new QuizResponse(deckId, "DEFINITION_TO_TERM", List.of());
        }

        Collections.shuffle(pool, random);
        int questionCount = Math.min(Math.max(count, 1), Math.min(MAX_QUIZ_QUESTIONS, pool.size()));

        List<QuizResponse.QuizQuestion> questions = new ArrayList<>(questionCount);
        for (int i = 0; i < questionCount; i++) {
            questions.add(buildQuestion(pool.get(i), deck.cards()));
        }
        return new QuizResponse(deckId, "DEFINITION_TO_TERM", questions);
    }

    /**
     * Prompt = definition, options = terms. Distractors come from the same deck;
     * small decks simply get fewer options. The correct answer is never sent to the client.
     */
    private QuizResponse.QuizQuestion buildQuestion(DeckView.DeckCard target, List<DeckView.DeckCard> deckCards) {
        List<DeckView.DeckCard> distractors = deckCards.stream()
                .filter(c -> !c.cardId().equals(target.cardId()))
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(distractors, random);

        List<QuizResponse.QuizOption> options = new ArrayList<>(QUIZ_OPTION_COUNT);
        options.add(new QuizResponse.QuizOption(target.cardId(), target.term()));
        distractors.stream()
                .limit(QUIZ_OPTION_COUNT - 1)
                .forEach(c -> options.add(new QuizResponse.QuizOption(c.cardId(), c.term())));
        Collections.shuffle(options, random);

        return new QuizResponse.QuizQuestion(target.cardId(), target.definition(), options);
    }

    // ---- Answer grading ----

    /**
     * Grades one answer, advances the state machine, persists progress + attempt history.
     */
    @Override
    @Transactional
    public StudyAnswerResponse answer(Long deckId, StudyAnswerRequest request, Long userId) {
        DeckView deck = deckAccessPort.loadViewableDeck(deckId, userId);

        StudyCard card = cardReader.findByIdAndDeckId(request.cardId(), deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", request.cardId()));

        StudyCard selected = request.selectedCardId() == null ? null
                : cardReader.findByIdAndDeckId(request.selectedCardId(), deckId).orElse(null);
        boolean correct = selected != null && selected.cardId().equals(card.cardId());

        CardProgress progress = getOrCreateProgress(userId, card.cardId());
        if (correct) {
            progress.recordCorrect();
        } else {
            progress.recordIncorrect();
        }
        // New progress rows must be persisted explicitly (no dirty checking outside JPA).
        cardProgressStore.save(progress);

        studyAttemptStore.save(StudyAttempt.record(
                userId, card.cardId(), deckId, parseMode(request.mode()), correct,
                selected != null ? selected.cardId() : null, Instant.now()));

        return new StudyAnswerResponse(
                correct,
                card.cardId(),
                card.cardId(),
                card.term(),
                progress.getState(),
                progress.getConsecutiveCorrect(),
                deckProgress(deck, userId));
    }

    private static StudyMode parseMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return StudyMode.MULTIPLE_CHOICE;
        }
        return StudyMode.valueOf(mode.trim().toUpperCase());
    }

    // ---- Progress & star ----

    @Override
    @Transactional(readOnly = true)
    public DeckProgressResponse progress(Long deckId, Long userId) {
        DeckView deck = deckAccessPort.loadViewableDeck(deckId, userId);
        return deckProgress(deck, userId);
    }

    /** Toggles the user's starred flag on a card (works on public decks too — it's a personal note). */
    @Override
    @Transactional
    public CardProgressResponse toggleStar(Long deckId, Long cardId, Long userId) {
        deckAccessPort.loadViewableDeck(deckId, userId);
        StudyCard card = cardReader.findByIdAndDeckId(cardId, deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", cardId));

        CardProgress progress = getOrCreateProgress(userId, card.cardId());
        progress.toggleStar();
        cardProgressStore.save(progress);
        return CardProgressResponse.from(progress);
    }

    // ---- Helpers ----

    private DeckProgressResponse deckProgress(DeckView deck, Long userId) {
        Map<Long, CardProgress> progressByCard = loadProgressMap(userId, deck);

        long total = deck.cards().size();
        long mastered = 0;
        long stillLearning = 0;
        for (DeckView.DeckCard card : deck.cards()) {
            WordState state = stateOf(card, progressByCard);
            if (state == WordState.MASTERED) {
                mastered++;
            } else if (state == WordState.STILL_LEARNING) {
                stillLearning++;
            }
        }
        long notLearned = total - mastered - stillLearning;
        double percent = total == 0 ? 0.0 : Math.round(mastered * 1000.0 / total) / 10.0;
        return new DeckProgressResponse(total, mastered, stillLearning, notLearned, percent);
    }

    /** Finds or creates the progress row for a user/card pair. */
    private CardProgress getOrCreateProgress(Long userId, Long cardId) {
        return cardProgressStore.findByUserIdAndCardId(userId, cardId)
                .orElseGet(() -> CardProgress.start(userId, cardId));
    }

    private Map<Long, CardProgress> loadProgressMap(Long userId, DeckView deck) {
        List<Long> cardIds = deck.cards().stream().map(DeckView.DeckCard::cardId).toList();
        if (cardIds.isEmpty()) {
            return Map.of();
        }
        return cardProgressStore.findByUserIdAndCardIdIn(userId, cardIds).stream()
                .collect(Collectors.toMap(CardProgress::getCardId, Function.identity()));
    }

    private static WordState stateOf(DeckView.DeckCard card, Map<Long, CardProgress> progressByCard) {
        CardProgress progress = progressByCard.get(card.cardId());
        return progress != null ? progress.getState() : WordState.NOT_LEARNED;
    }

    private static boolean matchesFilters(DeckView.DeckCard card, Map<Long, CardProgress> progressByCard,
                                          WordState stateFilter, Boolean starredFilter) {
        CardProgress progress = progressByCard.get(card.cardId());
        WordState state = stateOf(card, progressByCard);
        boolean starred = progress != null && progress.isStarred();
        return (stateFilter == null || state == stateFilter)
                && (starredFilter == null || starred == starredFilter);
    }
}
