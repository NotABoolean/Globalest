package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: la excepción "madre" de todos los datos repetidos al registrarse.
 *
 * <p>Para qué sirve: permite tratar juntos el correo, el usuario y la empresa repetidos.
 *
 * <p>Por dentro: es "sealed": solo las clases de la lista permits pueden heredar de ella. Si aparece
 * un dato único nuevo, hay que añadirlo aquí a propósito.
 */
public sealed class DuplicateUserDataException extends RuntimeException
        permits DuplicateEmailException, DuplicateUsernameException, DuplicateCompanyNameException {
    protected DuplicateUserDataException(String message) {
        super(message);
    }
}