package com.sebas.globalest.tour.domain.exception;

/**
 * Qué es: el error de dominio cuando alguien intenta modificar un tour que no es suyo.
 *
 * <p>Para qué sirve: mantiene la capa de aplicación libre de Spring Security; el controlador global
 * lo traduce a HTTP 403 Forbidden.
 */
public class TourOwnershipRequiredException extends RuntimeException {
    public TourOwnershipRequiredException(String message) {
        super(message);
    }
}
