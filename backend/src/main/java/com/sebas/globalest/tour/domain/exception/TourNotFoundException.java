package com.sebas.globalest.tour.domain.exception;

import java.util.UUID;

/**
 * Qué es: el aviso de "ese tour no existe".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class TourNotFoundException extends RuntimeException {
    public TourNotFoundException(String message) {
        super(message);
    }

    public TourNotFoundException(UUID tourId) {
        super("No se encontró el tour con id: " + tourId);
    }
}
