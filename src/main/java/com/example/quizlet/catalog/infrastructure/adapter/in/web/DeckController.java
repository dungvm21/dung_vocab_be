package com.example.quizlet.catalog.infrastructure.adapter.in.web;

import com.example.quizlet.catalog.application.dto.DeckRequest;
import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.dto.FavoriteDeckResponse;
import com.example.quizlet.catalog.application.port.in.DeckService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Deck endpoints (inbound web adapter).
 *
 * Public (no auth):  GET /api/decks/search, GET /api/decks/{id}
 * Authenticated:     POST /api/decks, POST /api/decks/{id}/fork, GET /api/decks/me,
 *                    GET /api/decks/favorites, POST /api/decks/{id}/favorite,
 *                    PUT/DELETE /api/decks/{id}
 */
@RestController
@RequestMapping("/api/decks")
@RequiredArgsConstructor
public class DeckController {

    private final DeckService deckService;

    /** Search public decks. Example: /api/decks/search?q=english&category=IELTS */
    @GetMapping("/search")
    public ResponseEntity<Page<DeckResponse>> search(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        // Public GET: anonymous requests have no principal (null).
        Long userId = currentUser != null ? currentUser.getUserId() : null;
        return ResponseEntity.ok(deckService.searchPublic(userId, q, category, pageable));
    }

    /** Decks owned by the authenticated user (public and private). */
    @GetMapping("/me")
    public ResponseEntity<Page<DeckResponse>> myDecks(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(deckService.getMyDecks(currentUser.getUserId(), pageable));
    }

    /** Decks the authenticated user has favorited, most recently favorited first. */
    @GetMapping("/favorites")
    public ResponseEntity<Page<DeckResponse>> favorites(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(deckService.getFavoriteDecks(currentUser.getUserId(), pageable));
    }

    /** Toggle the favorite state of a viewable deck; returns the state after the toggle. */
    @PostMapping("/{id}/favorite")
    public ResponseEntity<FavoriteDeckResponse> toggleFavorite(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(deckService.toggleFavorite(id, currentUser.getUserId()));
    }

    /** Single deck — readable if public (anonymous OK), or by its owner. */
    @GetMapping("/{id}")
    public ResponseEntity<DeckResponse> getById(@PathVariable Long id,
                                                @AuthenticationPrincipal UserPrincipal currentUser) {
        // Public GET: anonymous requests have no principal (null), private decks still hide as 404.
        Long userId = currentUser != null ? currentUser.getUserId() : null;
        return ResponseEntity.ok(deckService.getById(id, userId));
    }

    /** Creates a deck owned by the authenticated user. */
    @PostMapping
    public ResponseEntity<DeckResponse> create(@Valid @RequestBody DeckRequest request,
                                               @AuthenticationPrincipal UserPrincipal currentUser) {
        DeckResponse created = deckService.create(request, currentUser.getUserId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(created);
    }

    /**
     * Forks a viewable deck (public, or the caller's own private one) into a
     * new private deck owned by the caller — all cards copied, the source
     * deck untouched. 404 for unknown or hidden private decks.
     */
    @PostMapping("/{id}/fork")
    public ResponseEntity<DeckResponse> fork(@PathVariable Long id,
                                             @AuthenticationPrincipal UserPrincipal currentUser) {
        DeckResponse created = deckService.fork(id, currentUser.getUserId());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/decks/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(created);
    }

    /** Full update. Owner only. */
    @PutMapping("/{id}")
    public ResponseEntity<DeckResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody DeckRequest request,
                                               @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(deckService.update(id, request, currentUser.getUserId()));
    }

    /** Delete. Owner only. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal UserPrincipal currentUser) {
        deckService.delete(id, currentUser.getUserId());
        return ResponseEntity.noContent().build();
    }
}
