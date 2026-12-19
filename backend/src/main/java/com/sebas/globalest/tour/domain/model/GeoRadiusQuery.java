package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: una búsqueda del tipo "a menos de X metros de aquí".
 *
 * <p>Para qué sirve: limita el radio a 100 km para que nadie pida medio planeta en una consulta.
 */
public record GeoRadiusQuery(GeoLocation center, double radiusMeters) {

    public static final double MAX_RADIUS_METERS = 100_000.0;

    public GeoRadiusQuery {
        if (center == null) {
            throw new IllegalArgumentException("El centro geográfico no puede ser nulo.");
        }
        if (!Double.isFinite(radiusMeters) || radiusMeters <= 0 || radiusMeters > MAX_RADIUS_METERS) {
            throw new IllegalArgumentException("El radio de búsqueda debe estar entre > 0 y 100000 metros.");
        }
    }
}
