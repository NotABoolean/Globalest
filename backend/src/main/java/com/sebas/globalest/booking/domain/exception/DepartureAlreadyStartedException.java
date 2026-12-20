package com.sebas.globalest.booking.domain.exception;

/**
 * Qué es: el aviso de "esa salida ya ha empezado".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409.
 */
public class DepartureAlreadyStartedException extends RuntimeException {
    public DepartureAlreadyStartedException() {
        super("Esta salida ya ha empezado y no admite más reservas.");
    }
}
