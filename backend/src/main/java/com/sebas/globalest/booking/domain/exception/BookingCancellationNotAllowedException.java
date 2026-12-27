package com.sebas.globalest.booking.domain.exception;

/**
 * Qué es: el aviso de "esta reserva no se puede cancelar".
 *
 * <p>Para qué sirve: ocurre si no es tuya o si ya estaba cancelada. El cliente lo recibe como un error
 * 409.
 */
public class BookingCancellationNotAllowedException extends RuntimeException {
    public BookingCancellationNotAllowedException(String message) {
        super(message);
    }
}
