package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

/**
 * Qué es: la puerta de entrada para reservar.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa CreateBookingService.
 */
public interface CreateBookingUseCase {
    Booking create(CreateBookingCommand command);
}
