package com.sebas.globalest.tour.domain.model;

import java.math.BigDecimal;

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
}
