package com.example.quizlet.shared.infrastructure.persistence;

import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import com.example.quizlet.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * V9 seed verification against the real database + real web stack:
 * the starter public decks exist, are owned by the non-authenticatable
 * system user, and a freshly registered user can study them immediately.
 */
@AutoConfigureMockMvc
class SeedStarterDataIntegrationTest extends IntegrationTestBase {

    private static final String SEED_USERNAME = "quizlet-official";
    private static final Pattern DECK_HDR = Pattern.compile("^## Deck \\d+$");
    private static final Pattern CARD = Pattern.compile("^(.+) \\| (.+)$");

    @Autowired
    AuthService authService;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    /** Per-deck card counts parsed from docs/seed/starter-vocabulary.md (source of truth). */
    private Map<String, Integer> expectedCounts() throws Exception {
        String raw = Files.readString(Path.of("docs/seed/starter-vocabulary.md"));
        Matcher first = Pattern.compile("^## Deck \\d+$", Pattern.MULTILINE).matcher(raw);
        assertThat(first.find()).isTrue();
        String body = raw.substring(first.start());
        Map<String, Integer> counts = new HashMap<>();
        String title = null;
        for (String line : body.split("\n")) {
            String s = line.trim();
            if (DECK_HDR.matcher(s).matches()) {
                continue;
            }
            if (s.startsWith("title:")) {
                title = s.substring("title:".length()).trim();
                counts.put(title, 0);
            } else if (title != null && s.split(" \\| ", -1).length == 2) {
                counts.merge(title, 1, Integer::sum);
            }
        }
        return counts;
    }

    private Long seedDeckId(String title) {
        return jdbc.queryForObject(
                "SELECT d.id FROM decks d JOIN users u ON u.id = d.creator_id " +
                "WHERE d.title = ? AND u.username = ?",
                Long.class, title, SEED_USERNAME);
    }

    private List<Long> seedCardIds(Long deckId) {
        return jdbc.queryForList("SELECT id FROM cards WHERE deck_id = ? ORDER BY id", Long.class, deckId);
    }

    // ------------------------------------------------------------------
    // Data assertions
    // ------------------------------------------------------------------

    @Test
    void seedsFifteenPublicDecks_ownedBySystemUser_withFileCardCounts() throws Exception {
        Map<String, Integer> expected = expectedCounts();
        assertThat(expected).hasSize(15);

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT d.title, d.is_public, count(c.id) AS card_count " +
                "FROM decks d JOIN users u ON u.id = d.creator_id " +
                "LEFT JOIN cards c ON c.deck_id = d.id " +
                "WHERE u.username = ? GROUP BY d.title, d.is_public", SEED_USERNAME);

        assertThat(rows).hasSize(15);
        Map<String, Integer> actual = new HashMap<>();
        for (Map<String, Object> r : rows) {
            assertThat(r.get("is_public")).isEqualTo(true);
            actual.put((String) r.get("title"),
                    ((Number) r.get("card_count")).intValue());
        }
        assertThat(actual).containsExactlyInAnyOrderEntriesOf(expected);

        Long totalCards = jdbc.queryForObject(
                "SELECT count(*) FROM cards c JOIN decks d ON d.id = c.deck_id " +
                "JOIN users u ON u.id = d.creator_id WHERE u.username = ?",
                Long.class, SEED_USERNAME);
        assertThat(totalCards).isEqualTo(292);
    }

    @Test
    void noDuplicateDeckTermPairs_andCardInsertOrderMatchesFile() {
        Integer dupes = jdbc.queryForObject(
                "SELECT count(*) FROM (SELECT deck_id, term FROM cards c " +
                "JOIN decks d ON d.id = c.deck_id JOIN users u ON u.id = d.creator_id " +
                "WHERE u.username = ? GROUP BY deck_id, term HAVING count(*) > 1) x",
                Integer.class, SEED_USERNAME);
        assertThat(dupes).isZero();

        // First card of 'Lớp 10' by id must be the first card of the file.
        Long deckId = seedDeckId("Lớp 10");
        String firstTerm = jdbc.queryForObject(
                "SELECT term FROM cards WHERE deck_id = ? ORDER BY id LIMIT 1",
                String.class, deckId);
        assertThat(firstTerm).isEqualTo("household chores");
    }

    @Test
    void systemUserCannotAuthenticate() {
        // Sanity: a BCrypt-format hash is stored (no plaintext).
        String hash = jdbc.queryForObject(
                "SELECT password FROM users WHERE username = ?", String.class, SEED_USERNAME);
        assertThat(hash).startsWith("$2");

        // Any known/guessed password fails on both the username and the email path.
        assertThatThrownBy(() -> authService.login(
                new LoginRequest(SEED_USERNAME, "Password1")))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> authService.login(
                new LoginRequest("quizlet-official@system.local", "Password1")))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> authService.login(
                new LoginRequest(SEED_USERNAME, "")))
                .isInstanceOf(InvalidCredentialsException.class);

        // Registration cannot take over the reserved username/email.
        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                SEED_USERNAME, "attacker@test.io", "Password1")))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "attacker", "quizlet-official@system.local", "Password1")))
                .isInstanceOf(RuntimeException.class);
    }

    // ------------------------------------------------------------------
    // Web flow: a brand-new user studies seeded content immediately
    // ------------------------------------------------------------------

    private String registerAndReturnToken() {
        String uniq = uniq();
        var reg = authService.register(new RegisterRequest(
                "seed_" + uniq, "seed_" + uniq + "@test.io", "Password1"));
        return reg.accessToken();
    }

    private MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    private JsonNode bodyOf(MvcResult result) throws Exception {
        return objectMapper.readTree(
                result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void freshUserCanSearchReadQuizAnswerAndSave_withoutOwningSeededDecks() throws Exception {
        String token = registerAndReturnToken();
        Long deckId = seedDeckId("Lớp 10");
        List<Long> cardIds = seedCardIds(deckId);
        assertThat(cardIds).hasSize(20);

        // Seeded decks are NOT in the user's own /me list.
        MvcResult me = mockMvc.perform(bearer(get("/api/decks/me?page=0&size=50"), token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode meBody = bodyOf(me);
        assertThat(meBody.get("totalElements").asLong()).isZero();

        // Anonymous search finds a seeded deck.
        MvcResult search = mockMvc.perform(get("/api/decks/search").param("q", "Lớp"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode searchBody = bodyOf(search);
        List<String> titles = new ArrayList<>();
        searchBody.get("content").forEach(n -> titles.add(n.get("title").asText()));
        assertThat(titles).contains("Lớp 10", "Lớp 11", "Lớp 12");

        // Anonymous card list of a seeded deck.
        MvcResult cards = mockMvc.perform(get("/api/decks/" + deckId + "/cards"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(bodyOf(cards).size()).isEqualTo(20);

        // Quiz: 10 questions, 4 distinct options each.
        MvcResult quiz = mockMvc.perform(bearer(
                        get("/api/decks/" + deckId + "/study/quiz").param("count", "10"), token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode quizBody = bodyOf(quiz);
        assertThat(quizBody.get("questions").size()).isEqualTo(10);
        Long askedCardId = null;
        Long wrongOptionId = null;
        for (JsonNode q : quizBody.get("questions")) {
            assertThat(q.get("options").size()).isEqualTo(4);
            HashSet<Long> optionIds = new HashSet<>();
            for (JsonNode o : q.get("options")) {
                optionIds.add(o.get("cardId").asLong());
            }
            assertThat(optionIds).hasSize(4);
            if (askedCardId == null) {
                askedCardId = q.get("cardId").asLong();
                for (JsonNode o : q.get("options")) {
                    if (o.get("cardId").asLong() != askedCardId) {
                        wrongOptionId = o.get("cardId").asLong();
                    }
                }
            }
        }

        // Server-side grading of a wrong pick.
        mockMvc.perform(bearer(
                        post("/api/decks/" + deckId + "/study/answer"), token)
                        .contentType("application/json")
                        .content("{\"cardId\":" + askedCardId +
                                ",\"selectedCardId\":" + wrongOptionId +
                                ",\"mode\":\"MULTIPLE_CHOICE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(false))
                .andExpect(jsonPath("$.correctCardId").value(askedCardId.intValue()));

        // Save a seeded card to the review queue.
        mockMvc.perform(bearer(post("/api/reviews/" + cardIds.get(0) + "/save"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true))
                .andExpect(jsonPath("$.cardId").value(cardIds.get(0).intValue()));

        // Non-owner cannot update or delete a seeded deck.
        mockMvc.perform(bearer(put("/api/decks/" + deckId), token)
                        .contentType("application/json")
                        .content("{\"title\":\"hacked\",\"description\":\"x\"," +
                                "\"category\":\"y\",\"isPublic\":true}"))
                .andExpect(status().isForbidden()); // owner guard -> 403

        mockMvc.perform(bearer(delete("/api/decks/" + deckId), token))
                .andExpect(status().isForbidden()); // owner guard -> 403

        // Seeded data survived the tamper attempts.
        assertThat(seedCardIds(deckId)).hasSize(20);
    }
}
