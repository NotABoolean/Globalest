package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el aviso de "hay una salida que ya ha empezado".
 *
 * <p>Para qué sirve: a quien está haciendo el tour no se le cancela a mitad. El cliente lo recibe como un error
 * 409 con el código DEPARTURE_IN_PROGRESS.
 */
public final class DepartureInProgressException extends RuntimeException {
    public DepartureInProgressException() {
        super("Hay una salida que ya ha empezado. Espera a que termine.");
    }
}
