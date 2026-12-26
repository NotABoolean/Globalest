package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.media.domain.port.in.PhotoSource;
import com.sebas.globalest.user.domain.model.User;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para poner, cambiar o quitar la foto de perfil.
 *
 * <p>Por dentro: la implementa ProfilePhotoService.
 */
public interface ProfilePhotoUseCase {
    User change(UUID userId, PhotoSource photo);

    User remove(UUID userId);
}
