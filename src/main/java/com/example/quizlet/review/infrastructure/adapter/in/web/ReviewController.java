package com.example.quizlet.review.infrastructure.adapter.in.web;

import com.example.quizlet.identity.infrastructure.adapter.out.security.UserPrincipal;
import com.example.quizlet.review.application.dto.DueReviewsResponse;
import com.example.quizlet.review.application.dto.EnrollmentResponse;
import com.example.quizlet.review.application.dto.ReviewRequest;
import com.example.quizlet.review.application.dto.ReviewResponse;
import com.example.quizlet.review.application.dto.SavedReviewResponse;
import com.example.quizlet.review.application.port.in.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * SRS review endpoints (all authenticated via the global anyRequest rule).
 *
 * GET    /api/reviews/due?limit=20          → cards due for review now
 * POST   /api/reviews/{cardId}              → submit quality score 1–4, get new schedule
 * POST   /api/reviews/{cardId}/save         → add one card to the review queue (due now)
 * POST   /api/reviews/decks/{deckId}/enroll → add all deck cards to the review queue
 * DELETE /api/reviews/{cardId}              → remove card from the review queue
 */
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping("/due")
    public DueReviewsResponse due(@RequestParam(defaultValue = "20") int limit,
                                  @AuthenticationPrincipal UserPrincipal currentUser) {
        return reviewService.getDueReviews(currentUser.getUserId(), limit);
    }

    /** Enroll a whole deck. Declared before /{cardId} so "decks" is never read as a card id. */
    @PostMapping("/decks/{deckId}/enroll")
    public EnrollmentResponse enrollDeck(@PathVariable Long deckId,
                                         @AuthenticationPrincipal UserPrincipal currentUser) {
        return reviewService.enrollDeck(deckId, currentUser.getUserId());
    }

    @PostMapping("/{cardId}")
    public ReviewResponse review(@PathVariable Long cardId,
                                 @Valid @RequestBody ReviewRequest request,
                                 @AuthenticationPrincipal UserPrincipal currentUser) {
        return reviewService.submitReview(cardId, request, currentUser.getUserId());
    }

    @PostMapping("/{cardId}/save")
    public SavedReviewResponse save(@PathVariable Long cardId,
                                    @AuthenticationPrincipal UserPrincipal currentUser) {
        return reviewService.saveToReviewList(cardId, currentUser.getUserId());
    }

    @GetMapping("/saved")
    public List<Long> savedCardIds(@AuthenticationPrincipal UserPrincipal currentUser) {
        return reviewService.savedCardIds(currentUser.getUserId());
    }

    @DeleteMapping("/{cardId}")
    public ResponseEntity<Void> remove(@PathVariable Long cardId,
                                       @AuthenticationPrincipal UserPrincipal currentUser) {
        reviewService.removeFromReviewList(cardId, currentUser.getUserId());
        return ResponseEntity.noContent().build();
    }
}
