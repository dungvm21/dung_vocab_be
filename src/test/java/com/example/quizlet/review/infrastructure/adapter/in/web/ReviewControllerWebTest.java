package com.example.quizlet.review.infrastructure.adapter.in.web;

import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService;
import com.example.quizlet.identity.infrastructure.config.SecurityConfig;
import com.example.quizlet.support.WebTestConfig;
import com.example.quizlet.review.application.dto.DueReviewsResponse;
import com.example.quizlet.review.application.dto.EnrollmentResponse;
import com.example.quizlet.review.application.dto.ReviewResponse;
import com.example.quizlet.review.application.dto.SavedReviewResponse;
import com.example.quizlet.review.application.port.in.ReviewService;
import com.example.quizlet.review.domain.model.ReviewStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static com.example.quizlet.support.TestPrincipals.auth;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer behavior pin for /api/reviews (all authenticated via anyRequest):
 * JSON shapes for due/submit/save/enroll/saved/remove, 403 anonymous,
 * 400 invalid quality.
 */
@WebMvcTest(ReviewController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class ReviewControllerWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    ReviewService reviewService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    @Test
    void due_auth_200_fullShape() throws Exception {
        when(reviewService.getDueReviews(7L, 5)).thenReturn(new DueReviewsResponse(1,
                Instant.parse("2025-01-01T00:00:00Z"),
                List.of(new DueReviewsResponse.ReviewItemResponse(
                        5L, "alpha", "first", "h1", 42L, ReviewStatus.REVIEW,
                        10, 2.5, 2, Instant.parse("2025-01-02T00:00:00Z")))));

        mockMvc.perform(get("/api/reviews/due?limit=5").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueCount").value(1))
                .andExpect(jsonPath("$.serverTime").value("2025-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].cardId").value(5))
                .andExpect(jsonPath("$.items[0].term").value("alpha"))
                .andExpect(jsonPath("$.items[0].definition").value("first"))
                .andExpect(jsonPath("$.items[0].hint").value("h1"))
                .andExpect(jsonPath("$.items[0].deckId").value(42))
                .andExpect(jsonPath("$.items[0].status").value("REVIEW"))
                .andExpect(jsonPath("$.items[0].intervalDays").value(10))
                .andExpect(jsonPath("$.items[0].easeFactor").value(2.5))
                .andExpect(jsonPath("$.items[0].repetition").value(2))
                .andExpect(jsonPath("$.items[0].nextReviewDate").value("2025-01-02T00:00:00Z"));
    }

    @Test
    void due_anon_403() throws Exception {
        mockMvc.perform(get("/api/reviews/due"))
                .andExpect(status().isForbidden());
    }

    @Test
    void submit_auth_200_fullShape() throws Exception {
        when(reviewService.submitReview(eq(5L), any(), eq(7L)))
                .thenReturn(new ReviewResponse(5L, 3, ReviewStatus.REVIEW,
                        10, 2.5, 2, Instant.parse("2025-01-02T00:00:00Z")));

        mockMvc.perform(post("/api/reviews/5").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quality":3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardId").value(5))
                .andExpect(jsonPath("$.quality").value(3))
                .andExpect(jsonPath("$.status").value("REVIEW"))
                .andExpect(jsonPath("$.intervalDays").value(10))
                .andExpect(jsonPath("$.easeFactor").value(2.5))
                .andExpect(jsonPath("$.repetition").value(2))
                .andExpect(jsonPath("$.nextReviewDate").value("2025-01-02T00:00:00Z"));
    }

    @Test
    void submit_quality5_400_validation() throws Exception {
        mockMvc.perform(post("/api/reviews/5").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quality":5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {quality=must be less than or equal to 4}"));
    }

    @Test
    void save_auth_200_fullShape() throws Exception {
        when(reviewService.saveToReviewList(5L, 7L))
                .thenReturn(new SavedReviewResponse(5L, true, ReviewStatus.LEARNING,
                        Instant.parse("2025-01-01T00:00:00Z")));

        mockMvc.perform(post("/api/reviews/5/save").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardId").value(5))
                .andExpect(jsonPath("$.saved").value(true))
                .andExpect(jsonPath("$.status").value("LEARNING"))
                .andExpect(jsonPath("$.nextReviewDate").value("2025-01-01T00:00:00Z"));
    }

    @Test
    void savedIds_auth_200_array() throws Exception {
        when(reviewService.savedCardIds(7L)).thenReturn(List.of(5L, 6L, 7L));

        mockMvc.perform(get("/api/reviews/saved").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value(5))
                .andExpect(jsonPath("$[1]").value(6))
                .andExpect(jsonPath("$[2]").value(7));
    }

    @Test
    void enrollDeck_auth_200_fullShape() throws Exception {
        when(reviewService.enrollDeck(42L, 7L))
                .thenReturn(new EnrollmentResponse(42L, 4, 3, 1));

        mockMvc.perform(post("/api/reviews/decks/42/enroll").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deckId").value(42))
                .andExpect(jsonPath("$.totalCards").value(4))
                .andExpect(jsonPath("$.newlyEnrolled").value(3))
                .andExpect(jsonPath("$.alreadyEnrolled").value(1));
    }

    @Test
    void remove_auth_204_noBody() throws Exception {
        mockMvc.perform(delete("/api/reviews/5").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }
}
