package com.sebas.globalest.booking.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Qué es: lo mínimo que hay que saber de un tour para reservarlo.
 *
 * <p>Para qué sirve: evita que el módulo de reservas dependa de la clase Tour completa.
 */
public record TourBookingTarget(UUID tourId, UUID authorId, int capacity, BigDecimal unitPrice) {
    public TourBookingTarget {
        if (tourId == null || authorId == null || unitPrice == null) {
            throw new IllegalArgumentException("Los datos del tour para reserva no pueden ser nulos.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("La capacidad del tour debe ser mayor que cero.");
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo.");
        }
    }
}
