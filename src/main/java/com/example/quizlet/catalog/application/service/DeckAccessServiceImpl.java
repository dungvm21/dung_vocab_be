package com.example.quizlet.catalog.application.service;

import com.example.quizlet.catalog.application.dto.DeckView;
import com.example.quizlet.catalog.application.port.in.DeckAccessPort;
import com.example.quizlet.catalog.application.port.out.DeckRepository;
import com.example.quizlet.catalog.domain.model.Card;
import com.example.quizlet.catalog.domain.model.Deck;
import com.example.quizlet.shared.domain.exception.AccessDeniedException;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementation of the {@link DeckAccessPort} — the published seam other
 * contexts use for deck visibility/ownership checks.
 */
@Service
@RequiredArgsConstructor
public class DeckAccessServiceImpl implements DeckAccessPort {

    private final DeckRepository deckRepository;

    @Override
    @Transactional(readOnly = true)
    public DeckView loadViewableDeck(Long deckId, Long userId) {
        return toView(loadViewable(deckId, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public void assertOwned(Long deckId, Long userId) {
        Deck deck = deckRepository.findById(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", deckId));
        if (!deck.isOwnedBy(userId)) {
            throw new AccessDeniedException("Only the deck owner can modify this deck");
        }
    }

    private Deck loadViewable(Long deckId, Long userId) {
        Deck deck = deckRepository.findById(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Deck", deckId));
        if (!deck.isViewableBy(userId)) {
            // Hide the existence of private decks from non-owners.
            throw new ResourceNotFoundException("Deck", deckId);
        }
        return deck;
    }

    private static DeckView toView(Deck deck) {
        return new DeckView(deck.getId(), deck.getCards().stream()
                .map(c -> new DeckView.DeckCard(c.getId(), c.getTerm(), c.getDefinition(), c.getHint()))
                .toList());
    }
}
