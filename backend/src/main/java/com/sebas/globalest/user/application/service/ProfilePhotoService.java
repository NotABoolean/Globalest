package com.sebas.globalest.user.application.service;

import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.media.domain.port.in.PhotoSource;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.ProfilePhotoUseCase;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el servicio de la foto de perfil.
 *
 * <p>Para qué sirve: la pone, la cambia o la quita. La anterior se borra del disco: si alguien quita su
 * foto, deja de existir y no solo de verse.
 *
 * <p>Por dentro: el nombre del archivo lo pone siempre el servidor. Si lo eligiera el cliente, alguien
 * podría apuntar a la foto de otra persona y borrarla al quitar la suya.
 */
@Service
public class ProfilePhotoService implements ProfilePhotoUseCase {

    private final UserRepository userRepository;
    private final PhotoLibraryUseCase photoLibrary;
    private final Clock clock;

    public ProfilePhotoService(UserRepository userRepository, PhotoLibraryUseCase photoLibrary, Clock clock) {
        this.userRepository = userRepository;
        this.photoLibrary = photoLibrary;
        this.clock = clock;
    }

    // change, se nutre de PhotoSource, PhotoLibraryUseCase, UserRepository y Clock para enviar (User) a -> UserController (vía ProfilePhotoUseCase)
    @Override
    public User change(UUID userId, PhotoSource photo) {
        String filename = photoLibrary.store(photo).filename();
        try {
            return replace(userId, filename);
        } catch (RuntimeException ex) {
            photoLibrary.delete(filename);
            throw ex;
        }
    }

    @Override
    public User remove(UUID userId) {
        return replace(userId, null);
    }

    private User replace(UUID userId, String filename) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));
        User updated = userRepository.update(user.withPhoto(filename, Instant.now(clock)));
        if (user.getPhoto() != null) {
            photoLibrary.delete(user.getPhoto());
        }
        return updated;
    }
}
