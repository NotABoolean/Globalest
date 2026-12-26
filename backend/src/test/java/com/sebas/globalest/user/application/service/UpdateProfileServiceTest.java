package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.in.UpdateProfileCommand;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateProfileServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private UpdateProfileService service;
    private final User user = UserTestDataBuilder.aUser().build();

    @BeforeEach
    void setUp() {
        service = new UpdateProfileService(userRepository, passwordHasher, Clock.fixed(NOW, ZoneOffset.UTC));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Cambiar el nombre no pide la contraseña")
    void shouldChangeNamesWithoutPassword() {
        when(userRepository.update(any())).thenAnswer(call -> call.getArgument(0));

        User updated = service.update(command(user.getEmail(), null));

        assertThat(updated.getFirstName()).isEqualTo("Ana");
        assertThat(updated.getUpdatedOn()).isEqualTo(NOW);
        verifyNoInteractions(passwordHasher);
    }

    @Test
    @DisplayName("Cambiar el correo exige la contraseña actual")
    void shouldRequirePasswordToChangeEmail() {
        var newEmail = new Email("nuevo@globalest.com");
        when(passwordHasher.matches("mala", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.update(command(newEmail, null))).isInstanceOf(WrongPasswordException.class);
        assertThatThrownBy(() -> service.update(command(newEmail, "mala"))).isInstanceOf(WrongPasswordException.class);
        verify(userRepository, never()).update(any());

        when(passwordHasher.matches("buena", user.getPasswordHash())).thenReturn(true);
        when(userRepository.update(any())).thenAnswer(call -> call.getArgument(0));
        assertThat(service.update(command(newEmail, "buena")).getEmail()).isEqualTo(newEmail);
    }

    private UpdateProfileCommand command(Email email, String currentPassword) {
        return new UpdateProfileCommand(
                user.getId(), user.getUsername(), "Ana", "Ruiz", null, email, null, currentPassword
        );
    }
}
