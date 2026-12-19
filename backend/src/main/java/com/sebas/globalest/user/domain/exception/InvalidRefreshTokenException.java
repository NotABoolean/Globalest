package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "este refresh token ya no vale".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 401 y debe pedir al usuario que inicie sesión
 * otra vez.
 */
public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException() {
        super("El refresh token es inválido, ha expirado o fue revocado.");
    }

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
