package com.sebas.globalest.booking.domain.exception;

import java.util.UUID;

public class BookingNotFoundException extends RuntimeException {
    public BookingNotFoundException(UUID bookingId) {
        super("No se encontró la reserva con id: " + bookingId);
    }
}
