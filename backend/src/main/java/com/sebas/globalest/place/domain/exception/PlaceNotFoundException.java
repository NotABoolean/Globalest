package com.sebas.globalest.place.domain.exception;

/**
 * Qué es: el aviso de "ese lugar no existe".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 404.
 */
public class PlaceNotFoundException extends RuntimeException {
    public PlaceNotFoundException() {
        super("No se encontró ningún lugar con ese nombre.");
    }
}
