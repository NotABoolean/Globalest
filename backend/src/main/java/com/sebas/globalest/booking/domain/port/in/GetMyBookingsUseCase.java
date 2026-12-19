package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: la puerta de entrada para listar las reservas propias.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa GetMyBookingsService.
 */
public interface GetMyBookingsUseCase {
    List<Booking> findByUser(UUID userId, int limit);
}
