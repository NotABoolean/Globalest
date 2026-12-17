package com.sebas.globalest.user.domain.model;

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
