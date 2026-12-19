package com.sebas.globalest.booking.domain.model;

/**
 * Qué es: los estados de una reserva.
 *
 * <p>Para qué sirve: CONFIRMED ocupa plazas y CANCELLED las deja libres.
 */
public enum BookingStatus {
    CONFIRMED, CANCELLED
}
