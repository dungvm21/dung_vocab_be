package com.example.quizlet.catalog.infrastructure.adapter.in.web;

import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.dto.FavoriteDeckResponse;
import com.example.quizlet.catalog.application.port.in.DeckService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService;
import com.example.quizlet.identity.infrastructure.config.SecurityConfig;
import com.example.quizlet.support.WebTestConfig;
import com.example.quizlet.shared.domain.exception.AccessDeniedException;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer behavior pin for /api/decks: status codes, JSON shapes,
 * 201 + Location on create, uniform error bodies, null-safe anonymous GETs.
 */
@WebMvcTest(DeckController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class DeckControllerWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    DeckService deckService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    private static DeckResponse deck(long id, String title, boolean isPublic) {
        return new DeckResponse(id, title, "desc", "test", isPublic, 7L,
                "user7", Instant.parse("2025-01-01T00:00:00Z"), null);
    }

    @Test
    void create_owner_201_locationHeader() throws Exception {
        when(deckService.create(any(), eq(7L))).thenReturn(deck(42L, "My Deck", true));

        mockMvc.perform(post("/api/decks").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"My Deck","description":"desc","category":"test","isPublic":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/decks/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.title").value("My Deck"))
                .andExpect(jsonPath("$.description").value("desc"))
                .andExpect(jsonPath("$.category").value("test"))
                .andExpect(jsonPath("$.isPublic").value(true))
                .andExpect(jsonPath("$.creatorId").value(7))
                .andExpect(jsonPath("$.creatorUsername").value("user7"))
                .andExpect(jsonPath("$.createdAt").value("2025-01-01T00:00:00Z"));
    }

    @Test
    void create_anon_403() throws Exception {
        mockMvc.perform(post("/api/decks").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"x","description":"","category":"","isPublic":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    void create_blankTitle_400() throws Exception {
        mockMvc.perform(post("/api/decks").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","description":"","category":"","isPublic":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {title=must not be blank}"));
    }

    @Test
    void getById_publicAnon_200_nullUserIdPassed() throws Exception {
        when(deckService.getById(eq(42L), isNull())).thenReturn(deck(42L, "Public Deck", true));

        mockMvc.perform(get("/api/decks/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.title").value("Public Deck"))
                .andExpect(jsonPath("$.isPublic").value(true));
    }

    @Test
    void getById_privateToAnon_404_hidden() throws Exception {
        when(deckService.getById(eq(43L), isNull()))
                .thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(get("/api/decks/43"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/decks/43"));
    }

    @Test
    void getById_missing_404() throws Exception {
        when(deckService.getById(eq(424242L), isNull()))
                .thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(get("/api/decks/424242"))
                .andExpect(status().isNotFound());
    }

    @Test
    void search_anon_200_pageJsonShape_favoritedAbsent() throws Exception {
        when(deckService.searchPublic(isNull(), eq("smoke"), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(deck(42L, "Smoke Deck", true)),
                        PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/search?q=smoke"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(42))
                .andExpect(jsonPath("$.content[0].title").value("Smoke Deck"))
                .andExpect(jsonPath("$.content[0].isPublic").value(true))
                .andExpect(jsonPath("$.content[0].favorited").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void me_anon_403_blockedBeforeController() throws Exception {
        // Matcher order: GET /api/decks/me is authenticated() BEFORE the public GET rule.
        mockMvc.perform(get("/api/decks/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void me_owner_200_pageJsonShape() throws Exception {
        when(deckService.getMyDecks(eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(deck(42L, "Mine", false)),
                        PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/me").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(42))
                .andExpect(jsonPath("$.content[0].isPublic").value(false));
    }

    @Test
    void update_owner_200() throws Exception {
        when(deckService.update(eq(42L), any(), eq(7L))).thenReturn(deck(42L, "v2", true));

        mockMvc.perform(put("/api/decks/42").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"v2","description":"d","category":"test","isPublic":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("v2"));
    }

    @Test
    void update_wrongOwner_403() throws Exception {
        when(deckService.update(eq(42L), any(), eq(9L)))
                .thenThrow(new AccessDeniedException("Not the deck owner"));

        mockMvc.perform(put("/api/decks/42").with(authentication(auth(9L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"hacked","description":"","category":"","isPublic":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"))
                .andExpect(jsonPath("$.path").value("/api/decks/42"));
    }

    @Test
    void delete_owner_204_noBody() throws Exception {
        mockMvc.perform(delete("/api/decks/42").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void delete_wrongOwner_403() throws Exception {
        org.mockito.Mockito.doThrow(new AccessDeniedException("Not the deck owner"))
                .when(deckService).delete(42L, 9L);

        mockMvc.perform(delete("/api/decks/42").with(authentication(auth(9L))).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    // ---------- favorites ----------

    @Test
    void search_authenticated_favoritedFlagPresent() throws Exception {
        when(deckService.searchPublic(eq(7L), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        new DeckResponse(42L, "Fav", "d", "c", true, 7L, "user7",
                                Instant.parse("2025-01-01T00:00:00Z"), true)),
                        PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/search").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].favorited").value(true));
    }

    @Test
    void toggleFavorite_anon_403() throws Exception {
        mockMvc.perform(post("/api/decks/42/favorite").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    void toggleFavorite_200_stateJson() throws Exception {
        when(deckService.toggleFavorite(42L, 7L)).thenReturn(new FavoriteDeckResponse(42L, true));

        mockMvc.perform(post("/api/decks/42/favorite").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deckId").value(42))
                .andExpect(jsonPath("$.favorited").value(true));
    }

    @Test
    void toggleFavorite_hiddenDeck_404() throws Exception {
        when(deckService.toggleFavorite(43L, 7L)).thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(post("/api/decks/43/favorite").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void favorites_anon_403_blockedBeforeController() throws Exception {
        mockMvc.perform(get("/api/decks/favorites"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    void favorites_200_pageJsonShape_favoritedTrue() throws Exception {
        when(deckService.getFavoriteDecks(eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        new DeckResponse(42L, "Fav Deck", "d", "c", true, 9L, "user9",
                                Instant.parse("2025-01-01T00:00:00Z"), true)),
                        PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/decks/favorites").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(42))
                .andExpect(jsonPath("$.content[0].title").value("Fav Deck"))
                .andExpect(jsonPath("$.content[0].favorited").value(true))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------- fork ----------

    @Test
    void fork_201_locationHeader_privateCopyShape() throws Exception {
        when(deckService.fork(42L, 7L)).thenReturn(
                new DeckResponse(57L, "Animals", "D", "C", false, 7L, "user7",
                        Instant.parse("2025-01-01T00:00:00Z"), false));

        mockMvc.perform(post("/api/decks/42/fork").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/decks/57"))
                .andExpect(jsonPath("$.id").value(57))
                .andExpect(jsonPath("$.title").value("Animals"))
                .andExpect(jsonPath("$.isPublic").value(false))
                .andExpect(jsonPath("$.favorited").value(false));
    }

    @Test
    void fork_anon_403() throws Exception {
        mockMvc.perform(post("/api/decks/42/fork").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    void fork_hiddenDeck_404() throws Exception {
        when(deckService.fork(43L, 7L)).thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(post("/api/decks/43/fork").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/decks/43/fork"));
    }

    @Test
    void getById_authenticated_favoritedFlagPresent() throws Exception {
        when(deckService.getById(eq(42L), eq(7L)))
                .thenReturn(new DeckResponse(42L, "Public Deck", "d", "c", true, 9L, "user9",
                        Instant.parse("2025-01-01T00:00:00Z"), true));

        mockMvc.perform(get("/api/decks/42").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorited").value(true));
    }
}
