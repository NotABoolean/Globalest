package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserCommand;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegisterUserServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-17T10:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private RegisterUserService registerUserService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        registerUserService = new RegisterUserService(userRepository, passwordHasher, fixedClock);
    }

    @Test
    @DisplayName("Debe registrar un usuario nuevo, hashear la contraseña y asignar timestamps UTC fijos")
    void shouldRegisterNewUserSuccessfully() {
        var command = new RegisterUserCommand(
                "  sebas_travel  ",
                "Sebastián",
                "Tovar",
                "García",
                new Email("Sebas@Globalest.com"),
                new Password("Globalest2026!"),
                Role.TRAVELER
        );
        var expectedHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue");

        when(userRepository.existsByEmail(command.email())).thenReturn(false);
        when(userRepository.existsByUsername("sebas_travel")).thenReturn(false);
        when(passwordHasher.hash(command.rawPassword())).thenReturn(expectedHash);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = registerUserService.register(command);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        assertThat(result).isSameAs(savedUser);
        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getUsername()).isEqualTo("sebas_travel");
        assertThat(savedUser.getEmail()).isEqualTo(new Email("sebas@globalest.com"));
        assertThat(savedUser.getPasswordHash()).isEqualTo(expectedHash);
        assertThat(savedUser.getRole()).isEqualTo(Role.TRAVELER);
        assertThat(savedUser.getCreatedOn()).isEqualTo(FIXED_INSTANT);
        assertThat(savedUser.getUpdatedOn()).isEqualTo(FIXED_INSTANT);
    }

    @Test
    @DisplayName("Debe lanzar DuplicateEmailException si el correo ya existe sin hashear ni guardar")
    void shouldThrowDuplicateEmailExceptionWhenEmailAlreadyExists() {
        var command = new RegisterUserCommand(
                "sebas_travel",
                "Sebastián",
                "Tovar",
                null,
                new Email("sebas@globalest.com"),
                new Password("Globalest2026!"),
                Role.TRAVELER
        );

        when(userRepository.existsByEmail(command.email())).thenReturn(true);

        assertThatThrownBy(() -> registerUserService.register(command))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("sebas@globalest.com");

        verify(passwordHasher, never()).hash(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Debe lanzar DuplicateUsernameException si el username ya existe sin hashear ni guardar")
    void shouldThrowDuplicateUsernameExceptionWhenUsernameAlreadyExists() {
        var command = new RegisterUserCommand(
                "sebas_travel",
                "Sebastián",
                "Tovar",
                null,
                new Email("sebas@globalest.com"),
                new Password("Globalest2026!"),
                Role.TRAVELER
        );

        when(userRepository.existsByEmail(command.email())).thenReturn(false);
        when(userRepository.existsByUsername("sebas_travel")).thenReturn(true);

        assertThatThrownBy(() -> registerUserService.register(command))
                .isInstanceOf(DuplicateUsernameException.class)
                .hasMessageContaining("sebas_travel");

        verify(passwordHasher, never()).hash(any());
        verify(userRepository, never()).save(any());
    }
}
