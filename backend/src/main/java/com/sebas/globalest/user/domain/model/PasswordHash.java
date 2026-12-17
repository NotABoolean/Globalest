package com.sebas.globalest.user.domain.model;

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
