package com.sebas.globalest.booking.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Qué es: lo mínimo que hay que saber de una salida de un tour para reservarla.
 *
 * <p>Para qué sirve: evita que el módulo de reservas dependa de la clase Tour completa. Las plazas
 * (capacity) son las de la salida, no las del tour.
 */
public record TourBookingTarget(
        UUID tourId,
        UUID authorId,
        int capacity,
        BigDecimal unitPrice,
        Departure departure
) {
    public TourBookingTarget {
        if (tourId == null || authorId == null || unitPrice == null || departure == null) {
            throw new IllegalArgumentException("Los datos del tour para reserva no pueden ser nulos.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("La capacidad de la salida debe ser mayor que cero.");
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo.");
        }
    }
}
