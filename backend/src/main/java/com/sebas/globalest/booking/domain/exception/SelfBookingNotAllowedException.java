package com.sebas.globalest.booking.domain.exception;

/**
 * Qué es: el aviso de "no puedes reservar tu propio tour".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 422.
 */
public class SelfBookingNotAllowedException extends RuntimeException {
    public SelfBookingNotAllowedException() {
        super("No puedes reservar plazas en tu propio tour.");
    }
}
