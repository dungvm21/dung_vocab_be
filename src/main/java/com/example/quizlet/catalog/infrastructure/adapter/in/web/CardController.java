package com.example.quizlet.catalog.infrastructure.adapter.in.web;

import com.example.quizlet.catalog.application.dto.CardRequest;
import com.example.quizlet.catalog.application.dto.CardResponse;
import com.example.quizlet.catalog.application.port.in.CardService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Card endpoints, nested under their deck (inbound web adapter).
 *
 * Public:  GET /api/decks/{deckId}/cards       (deck must be public or owned)
 * Owner:   POST /api/decks/{deckId}/cards,
 *          PUT /api/decks/{deckId}/cards/{cardId},
 *          DELETE /api/decks/{deckId}/cards/{cardId}
 */
@RestController
@RequestMapping("/api/decks/{deckId}/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @GetMapping
    public ResponseEntity<List<CardResponse>> list(@PathVariable Long deckId,
                                                   @AuthenticationPrincipal UserPrincipal currentUser) {
        // Public GET: anonymous requests have no principal (null), private decks still hide as 404.
        Long userId = currentUser != null ? currentUser.getUserId() : null;
        return ResponseEntity.ok(cardService.listByDeck(deckId, userId));
    }

    @PostMapping
    public ResponseEntity<CardResponse> create(@PathVariable Long deckId,
                                               @Valid @RequestBody CardRequest request,
                                               @AuthenticationPrincipal UserPrincipal currentUser) {
        CardResponse created = cardService.create(deckId, request, currentUser.getUserId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{cardId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(created);
    }

    @PutMapping("/{cardId}")
    public ResponseEntity<CardResponse> update(@PathVariable Long deckId,
                                               @PathVariable Long cardId,
                                               @Valid @RequestBody CardRequest request,
                                               @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(cardService.update(deckId, cardId, request, currentUser.getUserId()));
    }

    @DeleteMapping("/{cardId}")
    public ResponseEntity<Void> delete(@PathVariable Long deckId,
                                       @PathVariable Long cardId,
                                       @AuthenticationPrincipal UserPrincipal currentUser) {
        cardService.delete(deckId, cardId, currentUser.getUserId());
        return ResponseEntity.noContent().build();
    }
}
