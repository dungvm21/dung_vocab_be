package com.example.quizlet.catalog.infrastructure.adapter.in.web;

import com.example.quizlet.catalog.application.dto.CardResponse;
import com.example.quizlet.catalog.application.port.in.CardService;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.example.quizlet.support.TestPrincipals.auth;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer behavior pin for /api/decks/{deckId}/cards: status codes,
 * JSON shapes, 201 + Location, anonymous null-safe list, 403/404 mapping.
 */
@WebMvcTest(CardController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class CardControllerWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    CardService cardService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    private static CardResponse card(long id) {
        return new CardResponse(id, "alpha", "first", "h1", 42L);
    }

    @Test
    void list_anon_200_nullUserIdPassed() throws Exception {
        when(cardService.listByDeck(eq(42L), isNull())).thenReturn(List.of(card(1L), card(2L)));

        mockMvc.perform(get("/api/decks/42/cards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].term").value("alpha"))
                .andExpect(jsonPath("$[0].definition").value("first"))
                .andExpect(jsonPath("$[0].hint").value("h1"))
                .andExpect(jsonPath("$[0].deckId").value(42))
                .andExpect(jsonPath("$[1].id").value(2));
    }

    @Test
    void list_privateDeckToAnon_404_hidden() throws Exception {
        when(cardService.listByDeck(eq(43L), isNull()))
                .thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(get("/api/decks/43/cards"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_owner_201_locationHeader() throws Exception {
        when(cardService.create(eq(42L), any(), eq(7L))).thenReturn(card(5L));

        mockMvc.perform(post("/api/decks/42/cards").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"term":"alpha","definition":"first","hint":"h1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/decks/42/cards/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.term").value("alpha"))
                .andExpect(jsonPath("$.definition").value("first"))
                .andExpect(jsonPath("$.hint").value("h1"))
                .andExpect(jsonPath("$.deckId").value(42));
    }

    @Test
    void create_missingDeck_404() throws Exception {
        when(cardService.create(eq(424244L), any(), eq(7L)))
                .thenThrow(new ResourceNotFoundException("Deck not found"));

        mockMvc.perform(post("/api/decks/424244/cards").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"term":"x","definition":"y","hint":""}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.path").value("/api/decks/424244/cards"));
    }

    @Test
    void create_blankTerm_400() throws Exception {
        mockMvc.perform(post("/api/decks/42/cards").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"term":"","definition":"y","hint":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {term=must not be blank}"));
    }

    @Test
    void update_owner_200() throws Exception {
        when(cardService.update(eq(42L), eq(5L), any(), eq(7L)))
                .thenReturn(new CardResponse(5L, "alpha2", "first2", "h1", 42L));

        mockMvc.perform(put("/api/decks/42/cards/5").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"term":"alpha2","definition":"first2","hint":"h1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.term").value("alpha2"))
                .andExpect(jsonPath("$.definition").value("first2"));
    }

    @Test
    void update_wrongOwner_403() throws Exception {
        when(cardService.update(eq(42L), eq(5L), any(), eq(9L)))
                .thenThrow(new AccessDeniedException("Not the deck owner"));

        mockMvc.perform(put("/api/decks/42/cards/5").with(authentication(auth(9L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"term":"hacked","definition":"x","hint":""}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));
    }

    @Test
    void delete_owner_204_noBody() throws Exception {
        mockMvc.perform(delete("/api/decks/42/cards/5").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void delete_wrongOwner_403() throws Exception {
        doThrow(new AccessDeniedException("Not the deck owner"))
                .when(cardService).delete(42L, 5L, 9L);

        mockMvc.perform(delete("/api/decks/42/cards/5").with(authentication(auth(9L))).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
