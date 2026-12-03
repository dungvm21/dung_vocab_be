package com.example.quizlet.service.impl;

import com.example.quizlet.dto.deck.DeckRequest;
import com.example.quizlet.dto.deck.DeckResponse;
import com.example.quizlet.entity.Card;
import com.example.quizlet.entity.Deck;
import com.example.quizlet.entity.User;
import com.example.quizlet.event.DeckDeletedEvent;
import com.example.quizlet.exception.ResourceNotFoundException;
import com.example.quizlet.repository.CardProgressRepository;
import com.example.quizlet.repository.DeckRepository;
import com.example.quizlet.repository.StudyAttemptRepository;
import com.example.quizlet.repository.UserCardProgressRepository;
import com.example.quizlet.service.DeckService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementation of {@link DeckService}: ownership-guarded CRUD plus public search.
 */
@Service
@RequiredArgsConstructor
public class DeckServiceImpl implements DeckService {

    private final DeckRepository deckRepository;
    private final CardProgressRepository cardProgressRepository;
    private final StudyAttemptRepository studyAttemptRepository;
    private final UserCardProgressRepository userCardProgressRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Creates a deck owned by the currently authenticated user.
     */
    @Transactional
    public DeckResponse create(DeckRequest request, User currentUser) {
        Deck deck = Deck.builder()
                .title(request.title())
                .description(request.description())
                .category(request.category())
                .isPublic(request.isPublic())
                .creator(currentUser)
                .build();
        return DeckResponse.from(deckRepository.save(deck));
    }

    /**
     * Returns a single deck if it is public, or if the caller is its owner.
     */
    @Transactional(readOnly = true)
    public DeckResponse getById(Long id, User currentUser) {
        return DeckResponse.from(getViewable(id, currentUser));
    }

    /**
     * Search over PUBLIC decks by free-text query and/or exact category.
     * Blank values mean "no filter" for that dimension.
     */
    @Transactional(readOnly = true)
    public Page<DeckResponse> searchPublic(String query, String category, Pageable pageable) {
        String q = normalize(query);
        String cat = normalize(category);
        return deckRepository.searchPublicDecks(q, cat, pageable).map(DeckResponse::from);
    }

    /**
     * All decks owned by the given user (public and private).
     */
    @Transactional(readOnly = true)
    public Page<DeckResponse> getMyDecks(User currentUser, Pageable pageable) {
        return deckRepository.findByCreatorIdOrderByIdDesc(currentUser.getId(), pageable)
                .map(DeckResponse::from);
    }

    /**
     * Updates a deck. Only the owner may update it.
     */
    @Transactional
    public DeckResponse update(Long id, DeckRequest request, User currentUser) {
        Deck deck = getOwned(id, currentUser);
        deck.setTitle(request.title());
        deck.setDescription(request.description());
        deck.setCategory(request.category());
        deck.setPublic(request.isPublic());
        return DeckResponse.from(deck);
    }

    /**
     * Deletes a deck (and, via ON DELETE CASCADE, its cards plus every
     * per-user study record that references them). Owner only.
     *
     * Before deleting, snapshots the distinct users who studied this deck
     * (any mode) and publishes a {@link DeckDeletedEvent}; the notification
     * listener fires after commit, so a failed delete never sends mail.
     */
    @Transactional
    public void delete(Long id, User currentUser) {
        Deck deck = getOwned(id, currentUser);

        List<Long> cardIds = deck.getCards().stream().map(Card::getId).toList();
        // Dedup by id — entity equality is not reliable across managed/detached instances.
        Map<Long, User> learners = new LinkedHashMap<>();
        studyAttemptRepository.findUsersByDeckId(id).forEach(u -> learners.putIfAbsent(u.getId(), u));
        if (!cardIds.isEmpty()) {
            cardProgressRepository.findUsersByCardIds(cardIds).forEach(u -> learners.putIfAbsent(u.getId(), u));
            userCardProgressRepository.findUsersByCardIds(cardIds).forEach(u -> learners.putIfAbsent(u.getId(), u));
        }
        learners.remove(currentUser.getId()); // owner knows — no self-notification

        deckRepository.delete(deck);

        if (!learners.isEmpty()) {
            eventPublisher.publishEvent(new DeckDeletedEvent(
                    deck.getTitle(), currentUser.getUsername(), List.copyOf(learners.values())));
        }
    }

    /**
     * Fetches a deck the caller is allowed to see (public or owned).
     */
    @Transactional(readOnly = true)
    public Deck getViewable(Long id, User currentUser) {
        Deck deck = deckRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", id));

        boolean isOwner = currentUser != null && deck.getCreator().getId().equals(currentUser.getId());
        if (!deck.isPublic() && !isOwner) {
            // Hide the existence of private decks from non-owners.
            throw new ResourceNotFoundException("Deck", id);
        }
        return deck;
    }

    /**
     * Fetches a deck the caller owns; otherwise throws 403.
     */
    @Transactional(readOnly = true)
    public Deck getOwned(Long id, User currentUser) {
        Deck deck = deckRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", id));

        if (!deck.getCreator().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Only the deck owner can modify this deck");
        }
        return deck;
    }

    private static String normalize(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
