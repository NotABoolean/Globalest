package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el error que salta al registrarse con una contraseña demasiado común o fácil de adivinar.
 */
public class WeakPasswordException extends RuntimeException {
    public WeakPasswordException(String message) {
        super(message);
    }
}
