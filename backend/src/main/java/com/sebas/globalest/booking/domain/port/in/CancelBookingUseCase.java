package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para cancelar una reserva.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa CancelBookingService.
 */
public interface CancelBookingUseCase {
    Booking cancel(UUID bookingId, UUID requesterId);
}
