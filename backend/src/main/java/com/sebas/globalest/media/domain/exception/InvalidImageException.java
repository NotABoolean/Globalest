package com.sebas.globalest.media.domain.exception;

/**
 * Qué es: el aviso de "esta imagen no se puede aceptar".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 400.
 */
public class InvalidImageException extends RuntimeException {
    public InvalidImageException(String message) {
        super(message);
    }
}
