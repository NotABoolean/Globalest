package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.port.in.LoginCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequestDto(
        @NotBlank(message = "El correo electrónico es obligatorio.")
        @jakarta.validation.constraints.Email(message = "El formato del correo electrónico no es válido.")
        @Size(max = 255)
        String email,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(max = 1024)
        String password
) {
    // toCommand, se nutre de LoginRequestDto y Email para enviar (LoginCommand) a -> AuthController
    public LoginCommand toCommand() {
        return new LoginCommand(
                new com.sebas.globalest.user.domain.model.Email(email),
                password
        );
    }

    @Override
    public String toString() {
        return "LoginRequestDto[email=" + email + ", password=REDACTED]";
    }
}
