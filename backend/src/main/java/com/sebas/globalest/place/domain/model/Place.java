package com.sebas.globalest.place.domain.model;

/**
 * Qué es: un lugar del mundo con su punto en el mapa y hasta dónde llega.
 *
 * <p>Para qué sirve: quien busca escribe "Madrid"; para encontrar tours hacen falta unas coordenadas y un
 * radio en metros.
 */
public record Place(String name, double latitude, double longitude, double radiusMeters) {

    /** Una plaza o un monumento miden poco: se busca al menos a 5 km alrededor. */
    public static final double MIN_RADIUS_METERS = 5_000;
    /** El máximo que admite la búsqueda de tours cercanos. */
    public static final double MAX_RADIUS_METERS = 100_000;

    public Place {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del lugar es obligatorio.");
        }
        if (!(latitude >= -90 && latitude <= 90) || !(longitude >= -180 && longitude <= 180)) {
            throw new IllegalArgumentException("Las coordenadas del lugar no son válidas.");
        }
        radiusMeters = Math.clamp(radiusMeters, MIN_RADIUS_METERS, MAX_RADIUS_METERS);
    }
}
