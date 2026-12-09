package com.example.quizlet.shared.infrastructure.web;

import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.port.in.DeckService;
import com.example.quizlet.catalog.infrastructure.adapter.in.web.DeckController;
import com.example.quizlet.study.infrastructure.adapter.in.web.StudyController;
import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.identity.infrastructure.adapter.in.web.AuthController;
import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService;
import com.example.quizlet.identity.infrastructure.config.SecurityConfig;
import com.example.quizlet.support.WebTestConfig;
import com.example.quizlet.study.application.dto.QuizResponse;
import com.example.quizlet.study.application.port.in.StudyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static com.example.quizlet.support.TestPrincipals.auth;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins the security matcher ORDER (first match wins) against the real
 * SecurityFilterChain:
 *
 *   /api/auth/**                      permitAll
 *   /api/decks/&#42;/study/&#42;&#42;         authenticated   (BEFORE public GET rule)
 *   GET /api/decks/me                 authenticated   (BEFORE public GET rule)
 *   GET /api/decks/favorites          authenticated   (BEFORE public GET rule)
 *   GET /api/decks/&#42;&#42;               permitAll
 *   anyRequest                        authenticated
 *
 * /me, /favorites and /study/* are GETs under /api/decks/** — if the public
 * rule ever moves above them, these tests fail (anon would get 200 not 403).
 */
@WebMvcTest({DeckController.class, StudyController.class, AuthController.class})
@Import({SecurityConfig.class, WebTestConfig.class})
class SecurityMatcherOrderWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    DeckService deckService;

    @MockBean
    StudyService studyService;

    @MockBean
    AuthService authService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    @Test
    void me_anonymous_403() throws Exception {
        mockMvc.perform(get("/api/decks/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void me_authenticated_reachesController() throws Exception {
        when(deckService.getMyDecks(eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new DeckResponse(1L, "t", "d", "c",
                        true, 7L, "user7", Instant.parse("2025-01-01T00:00:00Z"), null)),
                        org.springframework.data.domain.PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/me").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    @Test
    void favorites_anonymous_403() throws Exception {
        mockMvc.perform(get("/api/decks/favorites"))
                .andExpect(status().isForbidden());
    }

    @Test
    void favorites_authenticated_reachesController() throws Exception {
        // Also pins literal-vs-{id} precedence: /favorites must hit the
        // favorites use case, not getById(Long.parseLong("favorites")).
        when(deckService.getFavoriteDecks(eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new DeckResponse(1L, "t", "d", "c",
                        true, 7L, "user7", Instant.parse("2025-01-01T00:00:00Z"), true)),
                        org.springframework.data.domain.PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/favorites").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].favorited").value(true));
    }

    @Test
    void studyQuiz_anonymous_403() throws Exception {
        mockMvc.perform(get("/api/decks/42/study/quiz"))
                .andExpect(status().isForbidden());
    }

    @Test
    void studyQuiz_authenticated_reachesController() throws Exception {
        when(studyService.generateQuiz(eq(42L), eq(7L), eq(10), isNull(), isNull()))
                .thenReturn(new QuizResponse(42L, "DEFINITION_TO_TERM", List.of()));

        mockMvc.perform(get("/api/decks/42/study/quiz").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deckId").value(42));
    }

    @Test
    void search_anonymous_200() throws Exception {
        when(deckService.searchPublic(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), org.springframework.data.domain.PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/decks/search"))
                .andExpect(status().isOk());
    }

    @Test
    void googleLogin_anonymous_reachesController_byPermitAll() throws Exception {
        // /api/auth/** permitAll covers the new POST /api/auth/google — proves the
        // addition did not disturb the matcher chain (protected routes below still 403).
        when(authService.googleLogin(any()))
                .thenReturn(new AuthResponse("a", "r", "Bearer", 1L, "g", "g@g.io", "ROLE_USER"));

        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"t\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("a"));
    }

    @Test
    void protectedRoutes_stillProtected_afterAuthChanges() throws Exception {
        // Spot-check the auth-only surface unchanged: study + deck writes
        // must still be blocked for anonymous callers.
        mockMvc.perform(get("/api/decks/42/study/quiz"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/decks/me"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/decks/favorites"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getPublicDeck_anonymous_200() throws Exception {
        when(deckService.getById(eq(42L), isNull()))
                .thenReturn(new DeckResponse(42L, "Public", "d", "c", true,
                        7L, "user7", Instant.parse("2025-01-01T00:00:00Z"), null));

        mockMvc.perform(get("/api/decks/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

}
