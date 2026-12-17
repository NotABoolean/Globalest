package com.sebas.globalest.user.domain.model;

import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt) {
    public IssuedToken {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El valor del token no puede ser nulo ni estar vacío.");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("La fecha de expiración del token no puede ser nula.");
        }
    }

    @Override
    public String toString() {
        return "IssuedToken[value=REDACTED, expiresAt=" + expiresAt + "]";
    }
}
