package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Qué es: el JSON que envía el cliente para eliminar su cuenta.
 *
 * <p>Por dentro: toString está cambiado para que la contraseña no acabe en un log por error.
 */
public record DeleteAccountRequestDto(
        @NotBlank(message = "La contraseña actual es obligatoria.")
        String currentPassword
) {
    @Override
    public String toString() {
        return "DeleteAccountRequestDto[REDACTED]";
    }
}
