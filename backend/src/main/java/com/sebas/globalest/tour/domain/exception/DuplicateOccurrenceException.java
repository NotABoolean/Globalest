package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el aviso de "este tour ya tiene una salida ese día a esa hora".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 con el código DUPLICATE_OCCURRENCE.
 */
public final class DuplicateOccurrenceException extends RuntimeException {
    public DuplicateOccurrenceException() {
        super("Este tour ya tiene una salida ese día a esa hora.");
    }
}
