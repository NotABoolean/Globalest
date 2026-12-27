package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.Password;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Qué es: el JSON que envía el cliente para cambiar su contraseña.
 *
 * <p>Por dentro: toString está cambiado para que las contraseñas no acaben en un log por error.
 */
public record ChangePasswordRequestDto(
        @NotBlank(message = "La contraseña actual es obligatoria.")
        String currentPassword,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(min = Password.MIN_LENGTH, max = Password.MAX_LENGTH, message = "La contraseña debe tener entre 15 y 128 caracteres.")
        String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequestDto[REDACTED]";
    }
}
