package com.example.quizlet.identity.infrastructure.adapter.in.web;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.identity.infrastructure.config.SecurityConfig;
import com.example.quizlet.support.WebTestConfig;
import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService;
import com.example.quizlet.shared.domain.exception.DuplicateResourceException;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer behavior pin for /api/auth/**: status codes + JSON shapes,
 * uniform 401 on bad credentials, 409 on duplicate, 400 validation body.
 */
@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class AuthControllerWebTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    AuthService authService;

    @MockBean
    JwtService jwtService;

    @MockBean
    AppUserDetailsService appUserDetailsService;

    private AuthResponse sampleResponse() {
        return new AuthResponse("acc.jwt", "ref.token", "Bearer", 1L,
                "alice", "alice@test.io", "ROLE_USER");
    }

    @Test
    void register_created_201_fullBody() throws Exception {
        when(authService.register(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"alice","email":"alice@test.io","password":"Password1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("ref.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@test.io"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));
    }

    @Test
    void register_duplicate_409() throws Exception {
        when(authService.register(any()))
                .thenThrow(new DuplicateResourceException("Username already taken"));

        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"alice","email":"alice@test.io","password":"Password1"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Username already taken"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void register_blankUsername_400_validationBody() throws Exception {
        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"","email":"alice@test.io","password":"Password1"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                // Blank username violates BOTH @NotBlank and @Size — the errors map
                // (putIfAbsent) keeps an arbitrary one of the two, so assert the
                // prefix and the field only, not the exact message.
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.startsWith("Validation failed: {username=")))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));
    }

    @Test
    void register_shortPassword_400_validationBody() throws Exception {
        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"alice","email":"alice@test.io","password":"short"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {password=size must be between 8 and 100}"));
    }

    @Test
    void login_ok_200_fullBody() throws Exception {
        when(authService.login(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"alice","password":"Password1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("ref.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));
    }

    @Test
    void login_wrongPassword_uniform401() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException("nope"));

        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"alice","password":"nope"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid username or password"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void login_missingField_400() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"Password1"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {usernameOrEmail=must not be blank}"));
    }

    @Test
    void refresh_ok_200() throws Exception {
        when(authService.refresh(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/refresh").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"some-token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("ref.token"));
    }

    @Test
    void refresh_blankToken_400() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void logout_204_noBody() throws Exception {
        mockMvc.perform(post("/api/auth/logout").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"some-token"}
                                """))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void anonymous_registerAllowed_byPermitAll() throws Exception {
        // Sanity: the /api/auth/** permitAll rule lets requests through unauthenticated.
        when(authService.login(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usernameOrEmail":"alice","password":"Password1"}
                                """))
                .andExpect(status().isOk());
    }

    // ---------- Google sign-in ----------

    @Test
    void google_ok_200_sameTokenPairShape() throws Exception {
        when(authService.googleLogin(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/google").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"valid-google-id-token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("ref.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@test.io"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));
    }

    @Test
    void google_anonymous_allowed_byPermitAll() throws Exception {
        // /api/auth/** is permitAll — no Bearer header, request reaches the controller.
        when(authService.googleLogin(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"valid-google-id-token"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void google_verificationFailure_uniform401() throws Exception {
        when(authService.googleLogin(any()))
                .thenThrow(new InvalidCredentialsException("Invalid Google token"));

        mockMvc.perform(post("/api/auth/google").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"tampered-token"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                // GlobalExceptionHandler rewrites every InvalidCredentialsException
                // to the same fixed message — no oracle about WHY it failed.
                .andExpect(jsonPath("$.message").value("Invalid username or password"))
                .andExpect(jsonPath("$.path").value("/api/auth/google"));
    }

    @Test
    void google_emailCollision_409() throws Exception {
        when(authService.googleLogin(any()))
                .thenThrow(new DuplicateResourceException(
                        "Email already registered. Please sign in with your password."));

        mockMvc.perform(post("/api/auth/google").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"token-with-local-email"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "Email already registered. Please sign in with your password."))
                .andExpect(jsonPath("$.path").value("/api/auth/google"));
    }

    @Test
    void google_blankToken_400() throws Exception {
        mockMvc.perform(post("/api/auth/google").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Validation failed: {idToken=must not be blank}"));
    }
}
