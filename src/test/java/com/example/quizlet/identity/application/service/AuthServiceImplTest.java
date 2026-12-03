package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;
import com.example.quizlet.identity.application.port.out.CredentialsVerifier;
import com.example.quizlet.identity.application.port.out.PasswordHasher;
import com.example.quizlet.identity.application.port.out.TokenIssuer;
import com.example.quizlet.identity.application.port.out.UserRepository;
import com.example.quizlet.identity.domain.model.Role;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.shared.domain.exception.DuplicateResourceException;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthServiceImpl} focused on the refresh-token feature:
 * token-pair issuance on register/login, refresh delegation, logout delegation,
 * and the uniform-error login contract.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final String ACCESS = "access-jwt";
    private static final String REFRESH = "opaque-refresh-raw";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordHasher passwordHasher;
    @Mock
    private CredentialsVerifier credentialsVerifier;
    @Mock
    private TokenIssuer tokenIssuer;
    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthServiceImpl service;

    private final User user = User.builder()
            .id(USER_ID)
            .username("dung")
            .email("dung@test.io")
            .password("bcrypt-hash")
            .role(Role.ROLE_USER)
            .build();

    // ---------- register / login issue a token PAIR ----------

    @Test
    @DisplayName("register: issues access + refresh tokens and returns user info")
    void registerIssuesTokenPair() {
        when(userRepository.existsByUsernameIgnoreCase("dung")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("dung@test.io")).thenReturn(false);
        when(passwordHasher.encode("secret123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(tokenIssuer.generateToken(user)).thenReturn(ACCESS);
        when(refreshTokenService.issue(user)).thenReturn(REFRESH);

        AuthResponse response = service.register(
                new RegisterRequest("dung", "dung@test.io", "secret123"));

        assertThat(response.accessToken()).isEqualTo(ACCESS);
        assertThat(response.refreshToken()).isEqualTo(REFRESH);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.username()).isEqualTo("dung");
        verify(refreshTokenService).issue(user);
    }

    @Test
    @DisplayName("login: issues access + refresh tokens for the authenticated principal")
    void loginIssuesTokenPair() {
        when(userRepository.findByUsername("dung")).thenReturn(Optional.of(user));
        when(credentialsVerifier.verify("dung", "secret123")).thenReturn(user);
        when(tokenIssuer.generateToken(user)).thenReturn(ACCESS);
        when(refreshTokenService.issue(user)).thenReturn(REFRESH);

        AuthResponse response = service.login(new LoginRequest("dung", "secret123"));

        assertThat(response.accessToken()).isEqualTo(ACCESS);
        assertThat(response.refreshToken()).isEqualTo(REFRESH);
        verify(refreshTokenService).issue(user);
    }

    // ---------- refresh ----------

    @Test
    @DisplayName("refresh: delegates to validateAndRotate and issues a fresh pair")
    void refreshDelegatesAndIssuesNewPair() {
        when(refreshTokenService.validateAndRotate("presented-raw")).thenReturn(user);
        when(tokenIssuer.generateToken(user)).thenReturn("new-access");
        when(refreshTokenService.issue(user)).thenReturn("new-refresh");

        AuthResponse response = service.refresh(new TokenRefreshRequest("presented-raw"));

        assertThat(response.accessToken()).isEqualTo("new-access");
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
        verify(refreshTokenService).validateAndRotate("presented-raw");
        verify(refreshTokenService).issue(user);
    }

    @Test
    @DisplayName("refresh: invalid token propagates InvalidCredentialsException (→ 401)")
    void refreshPropagatesBadCredentials() {
        when(refreshTokenService.validateAndRotate("bad"))
                .thenThrow(new InvalidCredentialsException("Invalid refresh token"));

        assertThatThrownBy(() -> service.refresh(new TokenRefreshRequest("bad")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(tokenIssuer, never()).generateToken(any());
        verify(refreshTokenService, never()).issue(any());
    }

    // ---------- logout ----------

    @Test
    @DisplayName("logout: delegates revocation of the presented refresh token")
    void logoutDelegatesRevocation() {
        service.logout(new TokenRefreshRequest("presented-raw"));

        verify(refreshTokenService).revoke("presented-raw");
    }

    // ---------- login error contract ----------

    @Test
    @DisplayName("login: unknown user → InvalidCredentialsException")
    void loginUnknownUserThrows() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("ghost", "secret123")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    @DisplayName("login: wrong password → InvalidCredentialsException with uniform message")
    void loginWrongPasswordThrows() {
        when(userRepository.findByUsername("dung")).thenReturn(Optional.of(user));
        when(credentialsVerifier.verify("dung", "wrong"))
                .thenThrow(new InvalidCredentialsException("whatever the provider said"));

        assertThatThrownBy(() -> service.login(new LoginRequest("dung", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password");
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    @DisplayName("register: duplicate username → DuplicateResourceException, no tokens issued")
    void registerDuplicateUsernameThrows() {
        when(userRepository.existsByUsernameIgnoreCase("dung")).thenReturn(true);

        assertThatThrownBy(() -> service.register(
                new RegisterRequest("dung", "dung@test.io", "secret123")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(refreshTokenService, never()).issue(any());
    }
}
