package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.sebas.globalest.user.domain.port.in.LoginCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Qué es: el JSON que envía el cliente para iniciar sesión.
 *
 * <p>Para qué sirve: lleva usuario o correo y contraseña. @JsonAlias permite que el campo también se
 * llame "email".
 */
public record LoginRequestDto(
        @JsonAlias("email")
        @NotBlank(message = "El usuario o correo electrónico es obligatorio.")
        @Size(max = 255, message = "El identificador no puede superar los 255 caracteres.")
        String identifier,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(max = 1024)
        String password
) {
    // toCommand, se nutre de LoginRequestDto para enviar (LoginCommand) a -> AuthController
    public LoginCommand toCommand() {
        return new LoginCommand(identifier, password);
    }

    @Override
    public String toString() {
        return "LoginRequestDto[identifier=" + identifier + ", password=REDACTED]";
    }
}
