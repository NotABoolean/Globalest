package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.time.Duration;

public final class TourPersistenceMapper {

    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    private TourPersistenceMapper() {
    }

    public static TourJpaEntity toEntity(Tour tour) {
        if (tour == null) {
            return null;
        }
        return new TourJpaEntity(
                tour.getId(),
                tour.getAuthorId(),
                tour.getAuthorRole(),
                tour.getName(),
                tour.getDescription(),
                tour.getPrice(),
                tour.getDuration().toSeconds(),
                toPoint(tour.getLocation()),
                tour.getCapacity(),
                tour.isPromoted(),
                tour.getCreatedAt(),
                tour.getUpdatedAt()
        );
    }

    public static Tour toDomain(TourJpaEntity entity) {
        if (entity == null) {
            return null;
        }
        return new Tour(
                entity.getId(),
                entity.getAuthorId(),
                entity.getAuthorRole(),
                entity.getName(),
                entity.getDescription(),
                entity.getPrice(),
                Duration.ofSeconds(entity.getDurationSeconds()),
                toDomain(entity.getLocation()),
                entity.getCapacity(),
                entity.isPromoted(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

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
