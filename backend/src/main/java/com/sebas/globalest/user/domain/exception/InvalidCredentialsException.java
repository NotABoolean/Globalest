package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "usuario o contraseña incorrectos".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 401. El mensaje no dice cuál de los dos datos
 * falla, a propósito.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Credenciales inválidas.");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
