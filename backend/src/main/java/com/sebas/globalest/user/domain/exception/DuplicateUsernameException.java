package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "ese nombre de usuario ya está cogido".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 con el código DUPLICATE_USERNAME.
 */
public final class DuplicateUsernameException extends DuplicateUserDataException {
    public DuplicateUsernameException(String message) {
        super(message);
    }
}
