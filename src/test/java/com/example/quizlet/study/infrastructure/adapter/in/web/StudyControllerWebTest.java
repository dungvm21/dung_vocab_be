package com.example.quizlet.study.infrastructure.adapter.in.web;

import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService;
import com.example.quizlet.identity.infrastructure.config.SecurityConfig;
import com.example.quizlet.support.WebTestConfig;
import com.example.quizlet.study.application.dto.CardProgressResponse;
import com.example.quizlet.study.application.dto.DeckProgressResponse;
import com.example.quizlet.study.application.dto.QuizResponse;
import com.example.quizlet.study.application.dto.StudyAnswerResponse;
import com.example.quizlet.study.application.port.in.StudyService;
import com.example.quizlet.study.domain.model.WordState;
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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer behavior pin for /api/decks/{deckId}/study/** (all authenticated):
 * JSON shapes for quiz/answer/progress/star, 403 for anonymous, 400 for bad
 * state filter / missing answer fields.
 */
@WebMvcTest(StudyController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class StudyControllerWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    StudyService studyService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    private static QuizResponse quiz() {
        return new QuizResponse(42L, "DEFINITION_TO_TERM", List.of(
                new QuizResponse.QuizQuestion(5L, "first", List.of(
                        new QuizResponse.QuizOption(5L, "alpha"),
                        new QuizResponse.QuizOption(6L, "beta"))),
                new QuizResponse.QuizQuestion(6L, "second", List.of(
                        new QuizResponse.QuizOption(5L, "alpha"),
                        new QuizResponse.QuizOption(6L, "beta")))));
    }

    private static DeckProgressResponse progress(long total, long mastered) {
        return new DeckProgressResponse(total, mastered, 1, total - mastered - 1, 50.0);
    }

    @Test
    void quiz_auth_200_fullShape() throws Exception {
        when(studyService.generateQuiz(42L, 7L, 10, null, null)).thenReturn(quiz());

        mockMvc.perform(get("/api/decks/42/study/quiz").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deckId").value(42))
                .andExpect(jsonPath("$.direction").value("DEFINITION_TO_TERM"))
                .andExpect(jsonPath("$.questions.length()").value(2))
                .andExpect(jsonPath("$.questions[0].cardId").value(5))
                .andExpect(jsonPath("$.questions[0].prompt").value("first"))
                .andExpect(jsonPath("$.questions[0].options.length()").value(2))
                .andExpect(jsonPath("$.questions[0].options[0].cardId").value(5))
                .andExpect(jsonPath("$.questions[0].options[0].text").value("alpha"));
    }

    @Test
    void quiz_anon_403_blockedBeforeController() throws Exception {
        // Matcher order: /api/decks/*/study/** is authenticated() BEFORE the public GET rule.
        mockMvc.perform(get("/api/decks/42/study/quiz"))
                .andExpect(status().isForbidden());
    }

    @Test
    void quiz_invalidState_400() throws Exception {
        mockMvc.perform(get("/api/decks/42/study/quiz?state=bogus").with(authentication(auth(7L))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void answer_auth_200_fullShape() throws Exception {
        when(studyService.answer(eq(42L), any(), eq(7L)))
                .thenReturn(new StudyAnswerResponse(true, 5L, 5L, "alpha",
                        WordState.STILL_LEARNING, 1, progress(4, 2)));

        mockMvc.perform(post("/api/decks/42/study/answer").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cardId":5,"selectedCardId":5,"mode":"MULTIPLE_CHOICE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.cardId").value(5))
                .andExpect(jsonPath("$.correctCardId").value(5))
                .andExpect(jsonPath("$.correctTerm").value("alpha"))
                .andExpect(jsonPath("$.state").value("STILL_LEARNING"))
                .andExpect(jsonPath("$.consecutiveCorrect").value(1))
                .andExpect(jsonPath("$.deckProgress.total").value(4))
                .andExpect(jsonPath("$.deckProgress.mastered").value(2))
                .andExpect(jsonPath("$.deckProgress.stillLearning").value(1))
                .andExpect(jsonPath("$.deckProgress.percent").value(50.0));
    }

    @Test
    void answer_missingCardId_400_validation() throws Exception {
        mockMvc.perform(post("/api/decks/42/study/answer").with(authentication(auth(7L))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"selectedCardId":5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {cardId=must not be null}"));
    }

    @Test
    void answer_anon_403() throws Exception {
        mockMvc.perform(post("/api/decks/42/study/answer").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cardId":5,"selectedCardId":5}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void progress_auth_200_fullShape() throws Exception {
        when(studyService.progress(42L, 7L)).thenReturn(progress(8, 3));

        mockMvc.perform(get("/api/decks/42/study/progress").with(authentication(auth(7L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(8))
                .andExpect(jsonPath("$.mastered").value(3))
                .andExpect(jsonPath("$.stillLearning").value(1))
                .andExpect(jsonPath("$.notLearned").value(4))
                .andExpect(jsonPath("$.percent").value(50.0));
    }

    @Test
    void star_auth_200_fullShape() throws Exception {
        when(studyService.toggleStar(42L, 5L, 7L))
                .thenReturn(new CardProgressResponse(5L, "STILL_LEARNING", 1, true));

        mockMvc.perform(post("/api/decks/42/study/cards/5/star").with(authentication(auth(7L))).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardId").value(5))
                .andExpect(jsonPath("$.state").value("STILL_LEARNING"))
                .andExpect(jsonPath("$.consecutiveCorrect").value(1))
                .andExpect(jsonPath("$.starred").value(true));
    }
}
