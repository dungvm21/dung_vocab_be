package com.example.quizlet.catalog.application.port.in;

import com.example.quizlet.catalog.application.dto.DeckRequest;
import com.example.quizlet.catalog.application.dto.DeckResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Deck use cases. {@code userId} is the authenticated caller (null only for
 * the public search use case, which ignores it).
 */
public interface DeckService {

    /** Search over PUBLIC decks by free-text query and/or exact category. */
    Page<DeckResponse> searchPublic(String query, String category, Pageable pageable);

    /** All decks owned by the caller (public and private). */
    Page<DeckResponse> getMyDecks(Long userId, Pageable pageable);

    /** Single deck — readable if public, or by its owner (else 404). */
    DeckResponse getById(Long id, Long userId);

    /** Creates a deck owned by the caller. */
    DeckResponse create(DeckRequest request, Long userId);

    /** Full update. Owner only (else 403). */
    DeckResponse update(Long id, DeckRequest request, Long userId);

    /** Delete. Owner only (else 403). */
    void delete(Long id, Long userId);
}
