package com.example.quizlet.catalog.application.port.in;

import com.example.quizlet.catalog.application.dto.DeckRequest;
import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.dto.FavoriteDeckResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Deck use cases. {@code userId} is the authenticated caller (null only for
 * the public search use case, which ignores it).
 */
public interface DeckService {

    /**
     * Search over PUBLIC decks by free-text query and/or exact category.
     * {@code userId} may be null (anonymous) — when present, results carry
     * the caller's favorited flag.
     */
    Page<DeckResponse> searchPublic(Long userId, String query, String category, Pageable pageable);

    /** All decks owned by the caller (public and private). */
    Page<DeckResponse> getMyDecks(Long userId, Pageable pageable);

    /** Single deck — readable if public, or by its owner (else 404). */
    DeckResponse getById(Long id, Long userId);

    /** Creates a deck owned by the caller. */
    DeckResponse create(DeckRequest request, Long userId);

    /**
     * Forks any viewable deck (public, or the caller's own private one) into
     * a NEW private deck owned by the caller, copying all cards. The source
     * deck is never modified. Unknown/hidden decks are 404.
     */
    DeckResponse fork(Long deckId, Long userId);

    /** Full update. Owner only (else 403). */
    DeckResponse update(Long id, DeckRequest request, Long userId);

    /** Delete. Owner only (else 403). */
    void delete(Long id, Long userId);

    /** Bookmark/unbookmark a viewable deck; returns the state after the toggle. */
    FavoriteDeckResponse toggleFavorite(Long deckId, Long userId);

    /** Decks the caller has favorited, most recently favorited first. */
    Page<DeckResponse> getFavoriteDecks(Long userId, Pageable pageable);
}
