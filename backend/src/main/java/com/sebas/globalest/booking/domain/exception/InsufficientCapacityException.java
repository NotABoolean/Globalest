package com.sebas.globalest.booking.domain.exception;

import java.util.UUID;

/**
 * Qué es: el aviso de "no quedan plazas suficientes".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 que dice cuántas quedan.
 */
public class InsufficientCapacityException extends RuntimeException {
    public InsufficientCapacityException(UUID tourId, int availableSeats, int requestedSeats) {
        super("No hay suficientes plazas disponibles para el tour " + tourId
                + " (disponibles: " + availableSeats + ", solicitadas: " + requestedSeats + ").");
    }
}
