package com.sebas.globalest.user.domain.model;

/**
 * Qué es: la contraseña ya convertida en hash, que es lo único que se guarda.
 *
 * <p>Para qué sirve: al ser un tipo distinto de Password, Java no te deja guardar por error la
 * contraseña real donde va el hash.
 */
public record PasswordHash(String value) {

    public PasswordHash {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El hash de la contraseña no puede ser nulo ni estar vacío.");
        }
    }

    @Override
    public String toString() {
        return "PasswordHash[REDACTED]";
    }
}
