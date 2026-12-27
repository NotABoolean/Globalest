package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.exception.WeakPasswordException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserCommand;
import com.sebas.globalest.user.domain.port.out.AccountMailer;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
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

    @Mock
    private AccountMailer accountMailer;

    private RegisterUserService registerUserService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        registerUserService = new RegisterUserService(userRepository, passwordHasher, accountMailer, fixedClock);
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
                new Password("gato-negro-2026!"),
                Role.TRAVELER,
                null
        );
        var expectedHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue");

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
    @DisplayName("Debe propagar DuplicateEmailException cuando userRepository.save detecta colisión de email")
    void shouldPropagateDuplicateEmailExceptionFromSave() {
        var command = new RegisterUserCommand(
                "sebas_travel",
                "Sebastián",
                "Tovar",
                null,
                new Email("sebas@globalest.com"),
                new Password("gato-negro-2026!"),
                Role.TRAVELER,
                null
        );
        var expectedHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue");

        when(passwordHasher.hash(command.rawPassword())).thenReturn(expectedHash);
        when(userRepository.save(any(User.class)))
                .thenThrow(new DuplicateEmailException("Ya existe un usuario registrado con el correo: sebas@globalest.com"));

        assertThatThrownBy(() -> registerUserService.register(command))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("sebas@globalest.com");
        verify(accountMailer, never()).accountCreated(any());
    }

    @Test
    @DisplayName("Avisa al correo con la cuenta ya guardada y, si el correo falla, la cuenta sigue creada")
    void shouldKeepTheAccountWhenTheMailerFails() {
        var command = new RegisterUserCommand(
                "sebas_travel", "Sebastián", "Tovar", null,
                new Email("sebas@globalest.com"), new Password("gato-negro-2026!"), Role.TRAVELER, null
        );
        when(passwordHasher.hash(command.rawPassword()))
                .thenReturn(new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue"));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new IllegalStateException("Correo caído")).when(accountMailer).accountCreated(any());

        User result = registerUserService.register(command);

        InOrder order = inOrder(userRepository, accountMailer);
        order.verify(userRepository).save(result);
        order.verify(accountMailer).accountCreated(result);
    }

    @Test
    @DisplayName("Debe propagar DuplicateUsernameException cuando userRepository.save detecta colisión de username")
    void shouldPropagateDuplicateUsernameExceptionFromSave() {
        var command = new RegisterUserCommand(
                "sebas_travel",
                "Sebastián",
                "Tovar",
                null,
                new Email("sebas@globalest.com"),
                new Password("gato-negro-2026!"),
                Role.TRAVELER,
                null
        );
        var expectedHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue");

        when(passwordHasher.hash(command.rawPassword())).thenReturn(expectedHash);
        when(userRepository.save(any(User.class)))
                .thenThrow(new DuplicateUsernameException("Ya existe un usuario registrado con el nombre de usuario: sebas_travel"));

        assertThatThrownBy(() -> registerUserService.register(command))
                .isInstanceOf(DuplicateUsernameException.class)
                .hasMessageContaining("sebas_travel");
    }

    @Test
    @DisplayName("Debe registrar una cuenta COMPANY con el nombre de la empresa saneado y en minúsculas")
    void shouldRegisterCompanyWithCompanyName() {
        var command = new RegisterUserCommand(
                "explora_madrid",
                "Explora",
                "Madrid",
                null,
                new Email("hola@exploramadrid.es"),
                new Password("gato-negro-2026!"),
                Role.COMPANY,
                "  Explora Madrid S.L. "
        );
        var expectedHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue");

        when(passwordHasher.hash(command.rawPassword())).thenReturn(expectedHash);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = registerUserService.register(command);

        assertThat(result.getRole()).isEqualTo(Role.COMPANY);
        assertThat(result.getCompanyName()).isEqualTo("explora madrid s.l.");
    }

    @Test
    @DisplayName("Debe rechazar una cuenta COMPANY sin nombre de empresa y no persistir nada")
    void shouldRejectCompanyWithoutCompanyName() {
        var command = new RegisterUserCommand(
                "explora_madrid",
                "Explora",
                "Madrid",
                null,
                new Email("hola@exploramadrid.es"),
                new Password("gato-negro-2026!"),
                Role.COMPANY,
                null
        );
        when(passwordHasher.hash(command.rawPassword()))
                .thenReturn(new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$hashedvalue"));

        assertThatThrownBy(() -> registerUserService.register(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre de la empresa");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Debe rechazar contraseñas comunes o iguales al usuario/email sin llamar a Argon2 ni BD")
    void shouldRejectWeakPasswordsBeforeHashing() {
        var common = new RegisterUserCommand(
                "sebas_travel", "Sebastián", "Tovar", null,
                new Email("sebas@globalest.com"), new Password("123456789012345"), Role.TRAVELER, null
        );
        var sameAsUser = new RegisterUserCommand(
                "sebas_travel_barcelona", "Sebastián", "Tovar", null,
                new Email("sebas@globalest.com"), new Password("sebas_travel_barcelona"), Role.TRAVELER, null
        );
        var padded = new RegisterUserCommand(
                "sebas_travel", "Sebastián", "Tovar", null,
                new Email("sebas@globalest.com"), new Password("Globalest2026!!!!"), Role.TRAVELER, null
        );

        assertThatThrownBy(() -> registerUserService.register(common))
                .isInstanceOf(WeakPasswordException.class);
        assertThatThrownBy(() -> registerUserService.register(sameAsUser))
                .isInstanceOf(WeakPasswordException.class);
        assertThatThrownBy(() -> registerUserService.register(padded))
                .isInstanceOf(WeakPasswordException.class);
        verify(passwordHasher, never()).hash(any());
        verify(userRepository, never()).save(any(User.class));
    }
}
