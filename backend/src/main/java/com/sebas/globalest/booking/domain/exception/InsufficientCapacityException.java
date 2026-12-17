package com.sebas.globalest.booking.domain.exception;

import java.util.UUID;

public class InsufficientCapacityException extends RuntimeException {
    public InsufficientCapacityException(UUID tourId, int availableSeats, int requestedSeats) {
        super("No hay suficientes plazas disponibles para el tour " + tourId
                + " (disponibles: " + availableSeats + ", solicitadas: " + requestedSeats + ").");
    }
}
