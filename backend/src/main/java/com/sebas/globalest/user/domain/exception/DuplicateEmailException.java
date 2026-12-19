package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "ese correo ya está registrado".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 con el código DUPLICATE_EMAIL.
 */
public final class DuplicateEmailException extends DuplicateUserDataException {
    public DuplicateEmailException(String message) {
        super(message);
    }
}
