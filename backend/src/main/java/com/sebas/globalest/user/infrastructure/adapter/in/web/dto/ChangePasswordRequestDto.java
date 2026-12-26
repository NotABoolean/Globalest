package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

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
        @Size(min = 8, max = 128, message = "La contraseña debe tener entre 8 y 128 caracteres.")
        String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequestDto[REDACTED]";
    }
}
