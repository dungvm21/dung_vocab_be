package com.example.quizlet.catalog.application.service;

import com.example.quizlet.catalog.application.dto.DeckRequest;
import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.dto.FavoriteDeckResponse;
import com.example.quizlet.catalog.application.event.DeckDeletedEvent;
import com.example.quizlet.catalog.application.port.in.DeckService;
import com.example.quizlet.catalog.application.port.out.DeckFavoriteStore;
import com.example.quizlet.catalog.application.port.out.DeckRepository;
import com.example.quizlet.catalog.application.port.out.ReviewParticipantReader;
import com.example.quizlet.catalog.application.port.out.StudyParticipantReader;
import com.example.quizlet.catalog.domain.model.Card;
import com.example.quizlet.catalog.domain.model.Deck;
import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.domain.exception.AccessDeniedException;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Implementation of the {@link DeckService} use cases: ownership-guarded CRUD
 * plus public search. Deleting a deck snapshots its learners and publishes a
 * {@link DeckDeletedEvent} (mail fires AFTER_COMMIT, never rolls back).
 */
@Service
@RequiredArgsConstructor
public class DeckServiceImpl implements DeckService {

    private final DeckRepository deckRepository;
    private final DeckFavoriteStore favoriteStore;
    private final StudyParticipantReader studyParticipantReader;
    private final ReviewParticipantReader reviewParticipantReader;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Search over PUBLIC decks by free-text query and/or exact category.
     * Blank values mean "no filter" for that dimension.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<DeckResponse> searchPublic(Long userId, String query, String category, Pageable pageable) {
        String q = normalize(query);
        String cat = normalize(category);
        return withFavorites(deckRepository.searchPublicDecks(q, cat, pageable), userId);
    }

    /**
     * All decks owned by the given user (public and private).
     */
    @Override
    @Transactional(readOnly = true)
    public Page<DeckResponse> getMyDecks(Long userId, Pageable pageable) {
        return withFavorites(deckRepository.findByCreatorIdOrderByIdDesc(userId, pageable), userId);
    }

    /**
     * Returns a single deck if it is public, or if the caller is its owner.
     */
    @Override
    @Transactional(readOnly = true)
    public DeckResponse getById(Long id, Long userId) {
        Deck deck = loadViewable(id, userId);
        Boolean favorited = userId != null
                ? favoriteStore.existsByUserIdAndDeckId(userId, id)
                : null;
        return DeckResponse.from(deck, favorited);
    }

    /**
     * Creates a deck owned by the given user.
     */
    @Override
    @Transactional
    public DeckResponse create(DeckRequest request, Long userId) {
        Deck deck = deckRepository.save(Deck.register(
                request.title(), request.description(), request.category(),
                request.isPublic(), userId, Instant.now()));
        return DeckResponse.from(deck);
    }

    /**
     * Forks a viewable deck into a new private deck owned by the caller.
     * {@code loadViewable} enforces the 404-on-hidden rule; the copy is a
     * plain new aggregate, so the cards ride the insert cascade (one save).
     * A fresh deck can never be favorited — the flag is constant false.
     */
    @Override
    @Transactional
    public DeckResponse fork(Long deckId, Long userId) {
        Deck source = loadViewable(deckId, userId);
        Deck copy = deckRepository.save(Deck.fork(source, userId, Instant.now()));
        return DeckResponse.from(copy, false);
    }

    /**
     * Updates a deck. Only the owner may update it.
     */
    @Override
    @Transactional
    public DeckResponse update(Long id, DeckRequest request, Long userId) {
        Deck deck = loadOwned(id, userId);
        deck.updateDetails(request.title(), request.description(),
                request.category(), request.isPublic());
        return DeckResponse.from(deckRepository.save(deck));
    }

    /**
     * Deletes a deck (and, via ON DELETE CASCADE, its cards plus every
     * per-user study record that references them). Owner only.
     *
     * Before deleting, snapshots the distinct users who studied this deck
     * (any mode) and publishes a {@link DeckDeletedEvent}; the notification
     * listener fires after commit, so a failed delete never sends mail.
     */
    @Override
    @Transactional
    public void delete(Long id, Long userId) {
        Deck deck = loadOwned(id, userId);

        List<Long> cardIds = deck.getCards().stream().map(Card::getId).toList();
        // Dedup by id — learner rows come from three different tables.
        Map<Long, DeckLearner> learners = new LinkedHashMap<>();
        studyParticipantReader.findStudyAttemptUsersByDeckId(id)
                .forEach(l -> learners.putIfAbsent(l.userId(), l));
        if (!cardIds.isEmpty()) {
            studyParticipantReader.findCardProgressUsersByCardIds(cardIds)
                    .forEach(l -> learners.putIfAbsent(l.userId(), l));
            reviewParticipantReader.findUsersByCardIds(cardIds)
                    .forEach(l -> learners.putIfAbsent(l.userId(), l));
        }
        learners.remove(userId); // owner knows — no self-notification

        deckRepository.delete(deck);

        if (!learners.isEmpty()) {
            eventPublisher.publishEvent(new DeckDeletedEvent(
                    deck.getTitle(), deck.getCreatorUsername(), List.copyOf(learners.values())));
        }
    }

    /**
     * Bookmarks/unbookmarks a viewable deck for the caller; returns the state
     * after the toggle. Hidden private decks look like 404s.
     */
    @Override
    @Transactional
    public FavoriteDeckResponse toggleFavorite(Long deckId, Long userId) {
        Deck deck = loadViewable(deckId, userId);
        boolean favorited;
        if (favoriteStore.existsByUserIdAndDeckId(userId, deckId)) {
            favoriteStore.delete(userId, deckId);
            favorited = false;
        } else {
            favoriteStore.save(userId, deckId);
            favorited = true;
        }
        return new FavoriteDeckResponse(deck.getId(), favorited);
    }

    /**
     * Decks the caller has favorited, most recently favorited first.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<DeckResponse> getFavoriteDecks(Long userId, Pageable pageable) {
        return favoriteStore.findFavoriteDecks(userId, pageable)
                .map(deck -> DeckResponse.from(deck, true));
    }

    /**
     * Maps a page of decks, enriching each with the caller's favorited flag
     * via a single batched query. Anonymous callers (null userId) get no flag.
     */
    private Page<DeckResponse> withFavorites(Page<Deck> decks, Long userId) {
        if (userId == null) {
            return decks.map(DeckResponse::from);
        }
        Set<Long> favoriteIds = new HashSet<>(favoriteStore.findFavoriteDeckIds(userId));
        return decks.map(deck -> DeckResponse.from(deck, favoriteIds.contains(deck.getId())));
    }

    // ---- Guards (same semantics as before: hidden private decks look like 404s) ----

    private Deck loadViewable(Long id, Long userId) {
        Deck deck = deckRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", id));
        if (!deck.isViewableBy(userId)) {
            throw new ResourceNotFoundException("Deck", id);
        }
        return deck;
    }

    private Deck loadOwned(Long id, Long userId) {
        Deck deck = deckRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", id));
        if (!deck.isOwnedBy(userId)) {
            throw new AccessDeniedException("Only the deck owner can modify this deck");
        }
        return deck;
    }

    private static String normalize(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
