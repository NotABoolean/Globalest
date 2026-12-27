package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el aviso de "faltan menos de 7 días y hay gente apuntada".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 con el código FORCE_MAJEURE_REQUIRED y entonces pide
 * el motivo.
 */
public final class ForceMajeureRequiredException extends RuntimeException {
    public ForceMajeureRequiredException(int bookedSeats) {
        super("Faltan menos de 7 días y hay "
                + (bookedSeats == 1 ? "1 plaza reservada" : bookedSeats + " plazas reservadas")
                + ". Solo se puede cancelar por causa mayor.");
    }
}
