package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.port.in.RegisterUserCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Qué es: el JSON que envía el cliente para registrarse.
 *
 * <p>Para qué sirve: las anotaciones (@NotBlank, @Size...) hacen un primer filtro y dan mensajes
 * claros por campo.
 *
 * <p>Por dentro: es solo el primer filtro. Las reglas de verdad están en User, que se aplican aunque
 * el usuario no llegue por HTTP.
 */
public record RegisterUserRequestDto(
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
        @jakarta.validation.constraints.Email(message = "El formato del correo electrónico no es válido.")
        @Size(max = 255)
        String email,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(min = Password.MIN_LENGTH, max = Password.MAX_LENGTH, message = "La contraseña debe tener entre 15 y 128 caracteres.")
        String password,

        @NotNull(message = "El rol es obligatorio.")
        Role role,

        // Obligatorio solo cuando role = COMPANY; la invariante vive en el dominio (User).
        @Size(max = 150, message = "El nombre de la empresa no puede superar 150 caracteres.")
        String companyName
) {
    /**
     * Convierte el JSON en el objeto que entiende el servicio. Aquí los textos sueltos pasan a ser
     * Email y Password.
     */
    // toCommand, se nutre de RegisterUserRequestDto, Email y Password para enviar (RegisterUserCommand) a -> UserController
    public RegisterUserCommand toCommand() {
        return new RegisterUserCommand(
                username,
                firstName,
                lastName,
                secondLastName,
                new com.sebas.globalest.user.domain.model.Email(email),
                new Password(password),
                role,
                companyName
        );
    }
}
