package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: un tour junto con su distancia en metros.
 *
 * <p>Para qué sirve: la distancia no es parte del tour: depende de desde dónde se busca. Por eso va en
 * un objeto aparte.
 */
public record TourWithDistance(Tour tour, double distanceMeters) {

    public TourWithDistance {
        if (tour == null) {
            throw new IllegalArgumentException("El tour no puede ser nulo.");
        }
        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException("La distancia debe ser un número finito no negativo.");
        }
    }
}
