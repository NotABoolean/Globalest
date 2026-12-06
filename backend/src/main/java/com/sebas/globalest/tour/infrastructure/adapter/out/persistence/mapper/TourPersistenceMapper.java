package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;

public class TourPersistenceMapper {

    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    public static Point toPoint(GeoLocation location) {
        if (location == null) {
            return null;
        }
        // JTS / PostGIS usa (X, Y) -> (longitud, latitud)
        return GEOMETRY_FACTORY.createPoint(new Coordinate(
                location.longitude().doubleValue(),
                location.latitude().doubleValue()
        ));
    }

    public static GeoLocation toDomain(Point point) {
        if (point == null) {
            return null;
        }
        // BigDecimal.valueOf(double) evita ruido binario (ej. 40.416775000000002...)
        return new GeoLocation(
                BigDecimal.valueOf(point.getY()), // latitud
                BigDecimal.valueOf(point.getX())  // longitud
        );
    }
}