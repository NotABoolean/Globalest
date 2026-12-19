package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el aviso de "solo las empresas pueden promocionar tours".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 403.
 */
public class TourPromotionNotAllowedException extends RuntimeException {
    public TourPromotionNotAllowedException() {
        super("Solo las cuentas de empresa pueden crear o marcar tours como promocionados.");
    }

    public TourPromotionNotAllowedException(String message) {
        super(message);
    }
}
