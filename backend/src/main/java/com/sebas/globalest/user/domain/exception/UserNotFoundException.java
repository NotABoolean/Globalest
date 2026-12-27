package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "ese usuario no existe".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException(String message) {
        super(message);
    }
}
