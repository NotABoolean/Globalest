package com.sebas.globalest.booking.domain.exception;

import java.util.UUID;

/**
 * Qué es: el aviso de "esa reserva no existe".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class BookingNotFoundException extends RuntimeException {
    public BookingNotFoundException(UUID bookingId) {
        super("No se encontró la reserva con id: " + bookingId);
    }
}
