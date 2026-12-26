package com.sebas.globalest.tour.domain.model;

import java.math.BigDecimal;

/**
 * Qué es: un recuadro del mapa, definido por dos esquinas.
 *
 * <p>Para qué sirve: representa la zona que el usuario ve en pantalla.
 *
 * <p>Por dentro: limitación conocida: no admite recuadros que crucen el meridiano 180 (por ejemplo, en
 * pleno Pacífico).
 */
public record GeoBoundingBox(
        BigDecimal minLat,
        BigDecimal minLon,
        BigDecimal maxLat,
        BigDecimal maxLon
) {
    public GeoBoundingBox {
        if (minLat == null || minLon == null || maxLat == null || maxLon == null) {
            throw new IllegalArgumentException("Las coordenadas del bounding box no pueden ser nulas.");
        }
        GeoLocation minCorner = new GeoLocation(minLat, minLon);
        GeoLocation maxCorner = new GeoLocation(maxLat, maxLon);
        minLat = minCorner.latitude();
        minLon = minCorner.longitude();
        maxLat = maxCorner.latitude();
        maxLon = maxCorner.longitude();
        if (minLat.compareTo(maxLat) > 0 || minLon.compareTo(maxLon) > 0) {
            throw new IllegalArgumentException("Las coordenadas mínimas no pueden ser mayores que las máximas.");
        }
    }

    public boolean contains(GeoLocation point) {
        return point.latitude().compareTo(minLat) >= 0 && point.latitude().compareTo(maxLat) <= 0
                && point.longitude().compareTo(minLon) >= 0 && point.longitude().compareTo(maxLon) <= 0;
    }
}
