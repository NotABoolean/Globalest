package com.sebas.globalest.booking.domain.exception;

/**
 * Qué es: el aviso de "esa clave ya se usó para otra reserva".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409.
 */
public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException(String message) {
        super(message);
    }
}
