package com.sebas.globalest.place.domain.exception;

/**
 * Qué es: el aviso de "ahora mismo no se pueden buscar lugares".
 *
 * <p>Para qué sirve: pasa si el servicio de mapas no responde o hay demasiada cola. El cliente lo recibe
 * como un error 503, que significa "prueba más tarde".
 */
public class PlaceSearchUnavailableException extends RuntimeException {
    public PlaceSearchUnavailableException(Throwable cause) {
        super("El buscador de lugares no responde. Prueba dentro de un momento.", cause);
    }
}
