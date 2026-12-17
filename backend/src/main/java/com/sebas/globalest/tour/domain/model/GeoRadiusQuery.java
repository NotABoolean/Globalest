package com.sebas.globalest.tour.domain.model;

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
