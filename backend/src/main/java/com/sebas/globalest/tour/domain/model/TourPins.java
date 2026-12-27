package com.sebas.globalest.tour.domain.model;

import java.util.List;

/**
 * Qué es: los pines de una zona y cuántos tours hay en total.
 *
 * <p>Para qué sirve: si hay más tours que pines, la aplicación sabe que al acercarse saldrán más. Si
 * están todos, no necesita volver a preguntar.
 */
public record TourPins(List<TourPin> pins, long total) {

    public TourPins {
        pins = List.copyOf(pins);
        if (total < pins.size()) {
            throw new IllegalArgumentException("El total no puede ser menor que los pines devueltos.");
        }
    }
}
