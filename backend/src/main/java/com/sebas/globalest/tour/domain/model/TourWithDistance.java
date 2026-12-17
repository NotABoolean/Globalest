package com.sebas.globalest.tour.domain.model;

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
