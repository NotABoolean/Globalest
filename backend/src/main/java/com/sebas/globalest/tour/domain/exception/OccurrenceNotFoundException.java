package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el aviso de "esa salida no existe, o ya se canceló".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class OccurrenceNotFoundException extends RuntimeException {
    public OccurrenceNotFoundException() {
        super("Esa salida ya no está disponible.");
    }
}
