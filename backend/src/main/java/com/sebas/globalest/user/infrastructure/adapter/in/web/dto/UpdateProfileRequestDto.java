package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.port.in.UpdateProfileCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Qué es: el JSON que envía el cliente para cambiar sus datos.
 *
 * <p>Para qué sirve: aplica los mismos límites que el registro. El tipo de cuenta no está en la lista: un
 * viajero no puede convertirse en empresa desde aquí.
 */
public record UpdateProfileRequestDto(
        @NotBlank(message = "El nombre de usuario es obligatorio.")
        @Size(min = 3, max = 50, message = "El nombre de usuario debe tener entre 3 y 50 caracteres.")
        String username,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100)
        String firstName,

        @NotBlank(message = "El primer apellido es obligatorio.")
        @Size(max = 100)
        String lastName,

        @Size(max = 100)
        String secondLastName,

        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato del correo electrónico no es válido.")
        @Size(max = 255)
        String email,

        @Size(max = 150, message = "El nombre de la empresa no puede superar 150 caracteres.")
        String companyName,

        // Solo hace falta si cambia el correo.
        String currentPassword
) {
    // toCommand, se nutre de UpdateProfileRequestDto y Email para enviar (UpdateProfileCommand) a -> UserController
    public UpdateProfileCommand toCommand(UUID userId) {
        return new UpdateProfileCommand(
                userId,
                username,
                firstName,
                lastName,
                secondLastName,
                new com.sebas.globalest.user.domain.model.Email(email),
                companyName,
                currentPassword
        );
    }

    @Override
    public String toString() {
        return "UpdateProfileRequestDto[username=" + username + "]";
    }
}
