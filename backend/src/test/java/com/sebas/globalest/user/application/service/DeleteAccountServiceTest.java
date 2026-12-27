package com.sebas.globalest.user.application.service;

import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import com.sebas.globalest.user.domain.port.out.UserToursPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeleteAccountServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserToursPort userTours;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private PhotoLibraryUseCase photoLibrary;

    @Mock
    private PlatformTransactionManager transactionManager;

    private DeleteAccountService service;
    private final User user = UserTestDataBuilder.aUser().build();

    @BeforeEach
    void setUp() {
        service = new DeleteAccountService(userRepository, userTours, passwordHasher, refreshTokenStore,
                photoLibrary, new TransactionTemplate(transactionManager));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Bloquea, borra, confirma y solo entonces cierra las sesiones y borra las fotos")
    void shouldCleanUpOnlyAfterCommit() {
        when(passwordHasher.matches("actual", user.getPasswordHash())).thenReturn(true);
        when(userTours.removeAllOf(user.getId())).thenReturn(List.of("tour.jpg"));
        when(userRepository.delete(user.getId())).thenReturn(Optional.of("perfil.jpg"));

        service.delete(user.getId(), "actual");

        InOrder order = inOrder(userRepository, userTours, transactionManager, refreshTokenStore, photoLibrary);
        order.verify(userRepository).lockForDeletion(user.getId());
        order.verify(userTours).removeAllOf(user.getId());
        order.verify(userRepository).delete(user.getId());
        order.verify(transactionManager).commit(any());
        order.verify(refreshTokenStore).revokeAll(user.getId());
        order.verify(photoLibrary).delete("tour.jpg");
        order.verify(photoLibrary).delete("perfil.jpg");
    }

    @Test
    @DisplayName("Si la transacción falla no se cierra ninguna sesión ni se borra ninguna foto")
    void shouldKeepPhotosWhenTheTransactionFails() {
        when(passwordHasher.matches("actual", user.getPasswordHash())).thenReturn(true);
        when(userTours.removeAllOf(user.getId())).thenReturn(List.of("tour.jpg"));
        when(userRepository.delete(user.getId())).thenThrow(new IllegalStateException("fallo"));

        assertThatThrownBy(() -> service.delete(user.getId(), "actual")).isInstanceOf(IllegalStateException.class);

        verify(transactionManager).rollback(any());
        verifyNoInteractions(refreshTokenStore, photoLibrary);
    }

    @Test
    @DisplayName("Si falla una limpieza posterior, la cuenta sigue eliminada y se intenta el resto")
    void shouldNotFailWhenCleanUpFails() {
        when(passwordHasher.matches("actual", user.getPasswordHash())).thenReturn(true);
        when(userTours.removeAllOf(user.getId())).thenReturn(List.of());
        when(userRepository.delete(user.getId())).thenReturn(Optional.of("perfil.jpg"));
        doThrow(new IllegalStateException("sin Redis")).when(refreshTokenStore).revokeAll(user.getId());

        service.delete(user.getId(), "actual");

        verify(photoLibrary).delete("perfil.jpg");
    }

    @Test
    @DisplayName("Con la contraseña mal no se borra nada")
    void shouldRejectWrongPassword() {
        when(passwordHasher.matches("mala", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.delete(user.getId(), "mala")).isInstanceOf(WrongPasswordException.class);

        verify(userRepository, never()).delete(any());
        verifyNoInteractions(userTours, refreshTokenStore, photoLibrary, transactionManager);
    }
}
