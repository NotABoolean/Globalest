package com.sebas.globalest.user.domain.model;

import java.time.Instant;

/**
 * Qué es: un token recién creado junto con su fecha de caducidad.
 *
 * <p>Para qué sirve: permite decirle al cliente hasta cuándo puede usarlo.
 *
 * <p>Por dentro: toString oculta el valor para que no acabe escrito en los logs.
 */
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
