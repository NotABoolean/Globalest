package com.sebas.globalest.tour.domain.exception;

import java.util.UUID;

/**
 * Qué es: el aviso de "esa salida no existe".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class OccurrenceNotFoundException extends RuntimeException {
    public OccurrenceNotFoundException(UUID occurrenceId) {
        super("No se encontró la salida con id: " + occurrenceId);
    }
}
