package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Email;
import java.util.Objects;

public record LoginCommand(String identifier, String rawPassword) {
    public LoginCommand {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("El usuario o correo electrónico es obligatorio.");
        }
        identifier = identifier.strip();
        if (identifier.length() > 255) {
            throw new IllegalArgumentException("El identificador no puede superar los 255 caracteres.");
        }
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
    }

    public LoginCommand(Email email, String rawPassword) {
        this(Objects.requireNonNull(email, "El correo electrónico es obligatorio.").value(), rawPassword);
    }

    @Override
    public String toString() {
        return "LoginCommand[identifier=" + identifier + ", rawPassword=REDACTED]";
    }
}
