package com.sebas.globalest.user.application.service;

import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.DeleteAccountUseCase;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import com.sebas.globalest.user.domain.port.out.UserToursPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: el servicio que elimina una cuenta.
 *
 * <p>Para qué sirve: borra a la persona, sus reservas, sus fotos y sus tours, y cancela las reservas
 * próximas que otros tenían en ellos. Sus reseñas se quedan sin nombre.
 *
 * <p>Por dentro: va en tres pasos. Comprueba la contraseña, borra todo lo de PostgreSQL en una transacción
 * y, solo si ha salido bien, cierra las sesiones y borra las fotos: un archivo borrado no se puede
 * recuperar si la transacción falla. Ojo: un access token ya emitido no caduca hasta 15 minutos después,
 * pero sin usuario no puede publicar ni reservar nada.
 */
// Sin @Transactional: Argon2id es lento a propósito y no debe retener una conexión.
@Service
public class DeleteAccountService implements DeleteAccountUseCase {

    private static final Logger log = LoggerFactory.getLogger(DeleteAccountService.class);

    private final UserRepository userRepository;
    private final UserToursPort userTours;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenStore refreshTokenStore;
    private final PhotoLibraryUseCase photoLibrary;
    private final TransactionTemplate transaction;

    public DeleteAccountService(
            UserRepository userRepository,
            UserToursPort userTours,
            PasswordHasher passwordHasher,
            RefreshTokenStore refreshTokenStore,
            PhotoLibraryUseCase photoLibrary,
            TransactionTemplate transaction
    ) {
        this.userRepository = userRepository;
        this.userTours = userTours;
        this.passwordHasher = passwordHasher;
        this.refreshTokenStore = refreshTokenStore;
        this.photoLibrary = photoLibrary;
        this.transaction = transaction;
    }

    // delete, se nutre de UserRepository, UserToursPort, PasswordHasher, RefreshTokenStore y PhotoLibraryUseCase para enviar (void) a -> UserController (vía DeleteAccountUseCase)
    @Override
    public void delete(UUID userId, String currentPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));
        CurrentPasswordCheck.verify(passwordHasher, user, currentPassword);

        List<String> photos = transaction.execute(_ -> {
            // Bloquear primero: así no puede colarse un tour o una reserva suya mientras se borra.
            userRepository.lockForDeletion(userId);
            List<String> unused = new ArrayList<>(userTours.removeAllOf(userId));
            userRepository.delete(userId).ifPresent(unused::add);
            return unused;
        });

        // La cuenta ya no existe. Si algo de esto falla se anota, pero no se le dice que no se ha borrado.
        cleanUp("las sesiones", () -> refreshTokenStore.revokeAll(userId));
        photos.forEach(photo -> cleanUp("la foto " + photo, () -> photoLibrary.delete(photo)));
    }

    private static void cleanUp(String what, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException ex) {
            log.warn("Cuenta eliminada, pero no se pudo limpiar {}.", what, ex);
        }
    }
}
