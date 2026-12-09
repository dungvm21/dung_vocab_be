package com.example.quizlet.identity.application.service;

import com.example.quizlet.identity.application.dto.AuthResponse;
import com.example.quizlet.identity.application.dto.GoogleLoginRequest;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.dto.TokenRefreshRequest;
import com.example.quizlet.identity.application.port.out.CredentialsVerifier;
import com.example.quizlet.identity.application.port.out.GoogleTokenVerifier;
import com.example.quizlet.identity.application.port.out.GoogleUserInfo;
import com.example.quizlet.identity.application.port.out.IdentityRepository;
import com.example.quizlet.identity.application.port.out.PasswordHasher;
import com.example.quizlet.identity.application.port.out.TokenIssuer;
import com.example.quizlet.identity.application.port.out.UserRepository;
import com.example.quizlet.identity.domain.model.AuthProvider;
import com.example.quizlet.identity.domain.model.Role;
import com.example.quizlet.identity.domain.model.User;
import com.example.quizlet.identity.domain.model.UserIdentity;
import com.example.quizlet.shared.domain.exception.DuplicateResourceException;
import com.example.quizlet.shared.domain.exception.InvalidCredentialsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthServiceImpl}: token-pair issuance on
 * register/login, refresh delegation, logout delegation, the uniform-error
 * login contract, and the Google sign-in use case (mocked ports — no network).
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final String ACCESS = "access-jwt";
    private static final String REFRESH = "opaque-refresh-raw";

    @Mock
    private UserRepository userRepository;
    @Mock
    private IdentityRepository identityRepository;
    @Mock
    private GoogleTokenVerifier googleTokenVerifier;
    @Mock
    private PasswordHasher passwordHasher;
    @Mock
    private CredentialsVerifier credentialsVerifier;
    @Mock
    private TokenIssuer tokenIssuer;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private AuthServiceImpl service;

    private final User user = User.builder()
            .id(USER_ID)
            .username("dung")
            .email("dung@test.io")
            .password("bcrypt-hash")
            .role(Role.ROLE_USER)
            .build();

    private final User googleUser = User.builder()
            .id(USER_ID)
            .username("dung")
            .email("dung@test.io")
            .password(null)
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

    // ---------- no-password (external) users can never log in ----------

    @Test
    @DisplayName("login: password-null (Google-created) user → 401, verifier never called")
    void loginNullPasswordUserRejected() {
        when(userRepository.findByUsername("dung")).thenReturn(Optional.of(googleUser));

        assertThatThrownBy(() -> service.login(new LoginRequest("dung", "anything")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password");
        verify(credentialsVerifier, never()).verify(any(), any());
        verify(refreshTokenService, never()).issue(any());
    }

    // ---------- Google sign-in ----------

    private void stubTokensFor(User u) {
        when(tokenIssuer.generateToken(u)).thenReturn(ACCESS);
        when(refreshTokenService.issue(u)).thenReturn(REFRESH);
    }

    private void stubCreatePath() {
        // Runs the create-callback (the service passes it to TransactionTemplate).
        when(transactionTemplate.execute(any()))
                .thenAnswer(inv -> ((TransactionCallback<AuthResponse>) inv.getArgument(0)).doInTransaction(null));
    }

    @Test
    @DisplayName("googleLogin: first login creates user (null password) + identity, issues tokens")
    void googleFirstLoginCreatesUserAndIdentity() {
        GoogleUserInfo info = new GoogleUserInfo("g-sub-1", "new@gmail.com", true, "New User");
        when(googleTokenVerifier.verify("id-token")).thenReturn(info);
        when(identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, "g-sub-1"))
                .thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase("new@gmail.com")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase(any())).thenReturn(false);
        User created = User.builder().id(99L).username("new") // local part of new@gmail.com
                .email("new@gmail.com").password(null).role(Role.ROLE_USER).build();
        when(userRepository.save(any(User.class))).thenReturn(created);
        stubCreatePath();
        stubTokensFor(created);

        AuthResponse response = service.googleLogin(new GoogleLoginRequest("id-token"));

        assertThat(response.accessToken()).isEqualTo(ACCESS);
        assertThat(response.refreshToken()).isEqualTo(REFRESH);
        assertThat(response.id()).isEqualTo(99L);
        verify(userRepository).save(any(User.class));
        verify(identityRepository).save(any(UserIdentity.class));
    }

    @Test
    @DisplayName("googleLogin: same subject again → same user, no new user/identity rows")
    void googleSecondLoginReturnsSameUser() {
        GoogleUserInfo info = new GoogleUserInfo("g-sub-1", "new@gmail.com", true, "New User");
        when(googleTokenVerifier.verify("id-token")).thenReturn(info);
        when(identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, "g-sub-1"))
                .thenReturn(Optional.of(UserIdentity.link(AuthProvider.GOOGLE, "g-sub-1", USER_ID)));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(googleUser));
        stubTokensFor(googleUser);

        AuthResponse response = service.googleLogin(new GoogleLoginRequest("id-token"));

        assertThat(response.id()).isEqualTo(USER_ID);
        verify(userRepository, never()).save(any(User.class));
        verify(identityRepository, never()).save(any(UserIdentity.class));
        verify(transactionTemplate, never()).execute(any());
    }

    @Test
    @DisplayName("googleLogin: any verification failure → 401, nothing persisted")
    void googleVerificationFailureThrows() {
        when(googleTokenVerifier.verify("bad-token"))
                .thenThrow(new InvalidCredentialsException("Invalid Google token"));

        assertThatThrownBy(() -> service.googleLogin(new GoogleLoginRequest("bad-token")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(userRepository, never()).save(any(User.class));
        verify(identityRepository, never()).save(any(UserIdentity.class));
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    @DisplayName("googleLogin: token email belongs to a local account → 409, no merge")
    void googleEmailCollisionReturns409() {
        GoogleUserInfo info = new GoogleUserInfo("g-sub-2", "dung@test.io", true, "Dung");
        when(googleTokenVerifier.verify("id-token")).thenReturn(info);
        when(identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, "g-sub-2"))
                .thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase("dung@test.io")).thenReturn(true);
        when(transactionTemplate.execute(any()))
                .thenAnswer(inv -> ((TransactionCallback<AuthResponse>) inv.getArgument(0)).doInTransaction(null));

        assertThatThrownBy(() -> service.googleLogin(new GoogleLoginRequest("id-token")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(userRepository, never()).save(any(User.class));
        verify(identityRepository, never()).save(any(UserIdentity.class));
    }

    @Test
    @DisplayName("googleLogin: username collision → suffixed candidate is used")
    void googleUsernameCollisionAppendsSuffix() {
        GoogleUserInfo info = new GoogleUserInfo("g-sub-3", "dung@gmail.com", true, "Dung G");
        when(googleTokenVerifier.verify("id-token")).thenReturn(info);
        when(identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, "g-sub-3"))
                .thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase("dung@gmail.com")).thenReturn(false);
        // The base candidate collides; any suffixed retry is free.
        when(userRepository.existsByUsernameIgnoreCase(any(String.class))).thenAnswer(inv ->
                inv.getArgument(0).equals("dung"));
        User created = User.builder().id(100L).username("dung1234")
                .email("dung@gmail.com").password(null).role(Role.ROLE_USER).build();
        when(userRepository.save(any(User.class))).thenReturn(created);
        stubCreatePath();
        stubTokensFor(created);

        AuthResponse response = service.googleLogin(new GoogleLoginRequest("id-token"));

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        // Base "dung" taken → retried candidate is base + 4 random digits.
        assertThat(captor.getValue().getUsername()).matches("dung\\d{4}");
        assertThat(captor.getValue().getPassword()).isNull();
    }

    @Test
    @DisplayName("googleLogin: concurrent first-login race lost → retry lookup issues tokens")
    void googleRaceLostRetriesLookup() {
        GoogleUserInfo info = new GoogleUserInfo("g-sub-1", "new@gmail.com", true, "New User");
        when(googleTokenVerifier.verify("id-token")).thenReturn(info);
        when(identityRepository.findByProviderAndSubject(AuthProvider.GOOGLE, "g-sub-1"))
                .thenReturn(Optional.empty())                       // first lookup: new user
                .thenReturn(Optional.of(UserIdentity.link(AuthProvider.GOOGLE, "g-sub-1", USER_ID))); // retry
        when(transactionTemplate.execute(any()))
                .thenThrow(new DataIntegrityViolationException("uk_user_identities_provider_subject"));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(googleUser));
        stubTokensFor(googleUser);

        AuthResponse response = service.googleLogin(new GoogleLoginRequest("id-token"));

        assertThat(response.id()).isEqualTo(USER_ID);
        verify(userRepository, never()).save(any(User.class));
    }
}
