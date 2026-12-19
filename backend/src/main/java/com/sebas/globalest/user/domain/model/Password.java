package com.sebas.globalest.user.domain.model;

/**
 * Qué es: la contraseña tal como la escribe el usuario, antes de convertirla en hash.
 *
 * <p>Para qué sirve: comprueba que tenga entre 8 y 128 caracteres.
 *
 * <p>Por dentro: toString está cambiado para que, si alguien la imprime en un log por error, salga
 * REDACTED y no la contraseña.
 */
public record Password(String value) {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    public Password {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede ser nula ni estar vacía.");
        }
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("La contraseña debe tener entre 8 y 128 caracteres.");
        }
    }

    @Override
    public String toString() {
        return "Password[REDACTED]";
    }
}
