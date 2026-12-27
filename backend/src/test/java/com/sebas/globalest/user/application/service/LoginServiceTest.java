package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.in.LoginCommand;
import com.sebas.globalest.user.domain.port.out.AccessTokenIssuer;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final PasswordHash DUMMY_HASH = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$dummy");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private AccessTokenIssuer accessTokenIssuer;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    private LoginService loginService;

    @BeforeEach
    void setUp() {
        when(passwordHasher.hash(any())).thenReturn(DUMMY_HASH);
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        loginService = new LoginService(userRepository, passwordHasher, accessTokenIssuer, refreshTokenStore, fixedClock);
    }

    @Test
    @DisplayName("Credenciales válidas deben emitir access token y refresh token, también con una contraseña más corta que el mínimo de ahora")
    void shouldReturnAuthTokensOnValidCredentials() {
        User user = UserTestDataBuilder.aUser().build();
        var command = new LoginCommand(user.getEmail(), "Globalest2026!");
        assertThat(command.rawPassword().length()).isLessThan(Password.MIN_LENGTH);
        var accessToken = new IssuedToken("jwt-token", FIXED_NOW.plusSeconds(900));
        var refreshToken = new IssuedToken("refresh-token", FIXED_NOW.plusSeconds(604800));

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordHasher.matches("Globalest2026!", user.getPasswordHash())).thenReturn(true);
        when(accessTokenIssuer.issueAccessToken(user, FIXED_NOW)).thenReturn(accessToken);
        when(refreshTokenStore.createAndStore(user.getId(), FIXED_NOW)).thenReturn(refreshToken);

        AuthTokens result = loginService.login(command);

        assertThat(result.accessToken()).isEqualTo(accessToken);
        assertThat(result.refreshToken()).isEqualTo(refreshToken);
    }

    @Test
    @DisplayName("Email inexistente debe verificar contra el hash señuelo y lanzar InvalidCredentialsException sin emitir tokens")
    void shouldRunTimingGuardAgainstDummyHashWhenEmailNotFound() {
        var email = new Email("desconocido@globalest.com");
        var command = new LoginCommand(email, "SomePassword123!");

        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());
        when(passwordHasher.matches("SomePassword123!", DUMMY_HASH)).thenReturn(false);

        assertThatThrownBy(() -> loginService.login(command))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordHasher).matches(eq("SomePassword123!"), eq(DUMMY_HASH));
        verifyNoInteractions(accessTokenIssuer, refreshTokenStore);
    }

    @Test
    @DisplayName("Credenciales válidas por username deben emitir access token y refresh token")
    void shouldReturnAuthTokensOnValidUsernameCredentials() {
        User user = UserTestDataBuilder.aUser().build();
        var command = new LoginCommand("sebas_tovar", "Globalest2026!");
        var accessToken = new IssuedToken("jwt-token", FIXED_NOW.plusSeconds(900));
        var refreshToken = new IssuedToken("refresh-token", FIXED_NOW.plusSeconds(604800));

        when(userRepository.findByUsernameIgnoreCase("sebas_tovar")).thenReturn(Optional.of(user));
        when(passwordHasher.matches("Globalest2026!", user.getPasswordHash())).thenReturn(true);
        when(accessTokenIssuer.issueAccessToken(user, FIXED_NOW)).thenReturn(accessToken);
        when(refreshTokenStore.createAndStore(user.getId(), FIXED_NOW)).thenReturn(refreshToken);

        AuthTokens result = loginService.login(command);

        assertThat(result.accessToken()).isEqualTo(accessToken);
        assertThat(result.refreshToken()).isEqualTo(refreshToken);
    }

    @Test
    @DisplayName("Username inexistente debe verificar contra el hash señuelo y lanzar InvalidCredentialsException sin emitir tokens")
    void shouldRunTimingGuardAgainstDummyHashWhenUsernameNotFound() {
        var command = new LoginCommand("usuario_fantasma", "SomePassword123!");

        when(userRepository.findByUsernameIgnoreCase("usuario_fantasma")).thenReturn(Optional.empty());
        when(passwordHasher.matches("SomePassword123!", DUMMY_HASH)).thenReturn(false);

        assertThatThrownBy(() -> loginService.login(command))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordHasher).matches(eq("SomePassword123!"), eq(DUMMY_HASH));
        verifyNoInteractions(accessTokenIssuer, refreshTokenStore);
    }

    @Test
    @DisplayName("Identificador con @ mal formado debe ejecutar timing guard y lanzar InvalidCredentialsException")
    void shouldRunTimingGuardWhenIdentifierContainsAtSignWithInvalidEmailFormat() {
        var command = new LoginCommand("not-an-email@", "SomePassword123!");

        when(passwordHasher.matches("SomePassword123!", DUMMY_HASH)).thenReturn(false);

        assertThatThrownBy(() -> loginService.login(command))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordHasher).matches(eq("SomePassword123!"), eq(DUMMY_HASH));
        verifyNoInteractions(userRepository, accessTokenIssuer, refreshTokenStore);
    }

    @Test
    @DisplayName("Contraseña incorrecta debe lanzar InvalidCredentialsException sin emitir tokens")
    void shouldThrowInvalidCredentialsWhenPasswordDoesNotMatch() {
        User user = UserTestDataBuilder.aUser().build();
        var command = new LoginCommand(user.getEmail(), "WrongPassword!");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordHasher.matches("WrongPassword!", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> loginService.login(command))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(accessTokenIssuer, refreshTokenStore);
    }

    @Test
    @DisplayName("Contraseña mayor de 128 caracteres debe lanzar InvalidCredentialsException antes de consultar BD o hasher")
    void shouldRejectOverlongPasswordBeforeHashingOrQueryingRepository() {
        var command = new LoginCommand(new Email("sebas@globalest.com"), "a".repeat(Password.MAX_LENGTH + 1));

        assertThatThrownBy(() -> loginService.login(command))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(userRepository, accessTokenIssuer, refreshTokenStore);
        verify(passwordHasher, org.mockito.Mockito.never()).matches(any(), any());
    }
}
