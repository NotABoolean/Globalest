package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Email;
import java.util.Objects;

public record LoginCommand(Email email, String rawPassword) {
    public LoginCommand {
        Objects.requireNonNull(email, "El correo electrónico es obligatorio.");
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
    }

    @Override
    public String toString() {
        return "LoginCommand[email=" + email + ", rawPassword=REDACTED]";
    }
}
