package com.example.quizlet.catalog.application.service;

import com.example.quizlet.catalog.application.dto.CardRequest;
import com.example.quizlet.catalog.application.dto.CardResponse;
import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.CardService;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.catalog.application.port.out.CardRepository;
import com.example.quizlet.catalog.domain.model.Card;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implementation of the {@link CardService} use cases: card CRUD guarded by
 * deck ownership/visibility.
 */
@Service
@RequiredArgsConstructor
public class CardServiceImpl implements CardService {

    private final CardRepository cardRepository;
    private final DeckAccessPort deckAccessPort;

    /**
     * Lists all cards of a deck (public decks readable by everyone).
     */
    @Override
    @Transactional(readOnly = true)
    public List<CardResponse> listByDeck(Long deckId, Long userId) {
        DeckView deck = deckAccessPort.loadViewableDeck(deckId, userId);
        return deck.cards().stream()
                .map(c -> new CardResponse(c.cardId(), c.term(), c.definition(), c.hint(), deckId))
                .toList();
    }

    /**
     * Adds a new card to a deck. Owner only.
     */
    @Override
    @Transactional
    public CardResponse create(Long deckId, CardRequest request, Long userId) {
        deckAccessPort.assertOwned(deckId, userId);

        Card card = cardRepository.save(Card.builder()
                .term(request.term())
                .definition(request.definition())
                .hint(request.hint())
                .deckId(deckId)
                .build());
        return CardResponse.from(card);
    }

    /**
     * Updates an existing card. Owner of the containing deck only.
     */
    @Override
    @Transactional
    public CardResponse update(Long deckId, Long cardId, CardRequest request, Long userId) {
        deckAccessPort.assertOwned(deckId, userId);
        Card card = findInDeck(cardId, deckId);

        card.updateDetails(request.term(), request.definition(), request.hint());
        return CardResponse.from(cardRepository.save(card));
    }

    /**
     * Deletes an existing card. Owner of the containing deck only.
     */
    @Override
    @Transactional
    public void delete(Long deckId, Long cardId, Long userId) {
        deckAccessPort.assertOwned(deckId, userId);
        Card card = findInDeck(cardId, deckId);
        cardRepository.delete(card);
    }

    /** Ensures the card exists AND belongs to the given deck (prevents cross-deck access). */
    private Card findInDeck(Long cardId, Long deckId) {
        return cardRepository.findByIdAndDeckId(cardId, deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Card", cardId));
    }
}
