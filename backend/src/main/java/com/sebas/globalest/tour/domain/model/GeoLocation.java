package com.sebas.globalest.tour.domain.model;

import java.math.BigDecimal;

/**
 * Qué es: un punto del mapa.
 *
 * <p>Para qué sirve: garantiza que la latitud y la longitud existen de verdad en la Tierra.
 */
public record GeoLocation(BigDecimal latitude, BigDecimal longitude) {

    private static final BigDecimal MIN_LAT = new BigDecimal("-90");
    private static final BigDecimal MAX_LAT = new BigDecimal("90");
    private static final BigDecimal MIN_LON = new BigDecimal("-180");
    private static final BigDecimal MAX_LON = new BigDecimal("180");

    public GeoLocation {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException("La latitud y la longitud no pueden ser nulas.");
        }
        if (latitude.compareTo(MIN_LAT) < 0 || latitude.compareTo(MAX_LAT) > 0) {
            throw new IllegalArgumentException("La latitud debe estar entre -90 y 90 grados.");
        }
        if (longitude.compareTo(MIN_LON) < 0 || longitude.compareTo(MAX_LON) > 0) {
            throw new IllegalArgumentException("La longitud debe estar entre -180 y 180 grados.");
        }

        // Normaliza ceros a la derecha (ej. 40.5000 -> 40.5) para que equals/hashCode sean consistentes
        latitude = latitude.stripTrailingZeros();
        longitude = longitude.stripTrailingZeros();
    }
}