package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Password;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para cambiar la contraseña.
 *
 * <p>Por dentro: la implementa ChangePasswordService. Al terminar, todas las sesiones quedan cerradas.
 */
public interface ChangePasswordUseCase {
    void change(UUID userId, String currentPassword, Password newPassword);
}
