package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.WeakPasswordException;
import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChangePasswordServiceTest {

    private static final Password NEW_PASSWORD = new Password("una frase bien larga");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    private ChangePasswordService service;
    private final User user = UserTestDataBuilder.aUser().build();

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZoneOffset.UTC);
        service = new ChangePasswordService(userRepository, passwordHasher, refreshTokenStore, clock);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Guarda el hash nuevo y después cierra todas las sesiones")
    void shouldStoreNewHashAndThenCloseEverySession() {
        var newHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$nuevo");
        when(passwordHasher.matches("actual", user.getPasswordHash())).thenReturn(true);
        when(passwordHasher.hash(NEW_PASSWORD)).thenReturn(newHash);

        service.change(user.getId(), "actual", NEW_PASSWORD);

        InOrder order = inOrder(userRepository, refreshTokenStore);
        order.verify(userRepository).update(argThat(updated -> updated.getPasswordHash().equals(newHash)));
        order.verify(refreshTokenStore).revokeAll(user.getId());
    }

    @Test
    @DisplayName("Con la contraseña actual mal, o demasiado larga, no cambia nada")
    void shouldRejectWrongCurrentPassword() {
        when(passwordHasher.matches("mala", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.change(user.getId(), "mala", NEW_PASSWORD))
                .isInstanceOf(WrongPasswordException.class);
        assertThatThrownBy(() -> service.change(user.getId(), "x".repeat(129), NEW_PASSWORD))
                .isInstanceOf(WrongPasswordException.class);

        verify(userRepository, never()).update(any());
        verifyNoInteractions(refreshTokenStore);
    }

    @Test
    @DisplayName("La contraseña nueva tampoco puede ser una de las más comunes")
    void shouldRejectCommonNewPassword() {
        when(passwordHasher.matches("actual", user.getPasswordHash())).thenReturn(true);

        assertThatThrownBy(() -> service.change(user.getId(), "actual", new Password("password123password")))
                .isInstanceOf(WeakPasswordException.class);

        verify(userRepository, never()).update(any());
    }
}
