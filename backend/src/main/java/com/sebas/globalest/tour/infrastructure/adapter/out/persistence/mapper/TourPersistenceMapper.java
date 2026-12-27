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

/**
 * Qué es: el traductor entre Tour (dominio) y TourJpaEntity (tabla).
 *
 * <p>Para qué sirve: mantiene separadas las reglas del negocio y la base de datos.
 *
 * <p>Por dentro: la parte delicada es la ubicación: las personas decimos "latitud, longitud", pero
 * PostGIS espera primero la longitud. Si se cruzan, los tours aparecen en otro continente.
 */
public final class TourPersistenceMapper {

    // 4326 es el código del sistema de coordenadas del GPS.
    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    private TourPersistenceMapper() {
    }

    // toEntity, se nutre de Tour y TourJpaEntity para enviar (TourJpaEntity) a -> TourPostgresAdapter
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

    // toDomain, se nutre de TourJpaEntity, Duration y GeoLocation para enviar (Tour) a -> TourPostgresAdapter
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

    // toPoint, se nutre de GeoLocation y GeometryFactory (JTS) para enviar (Point) a -> TourPersistenceMapper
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

    // toDomain, se nutre de Point (JTS) y BigDecimal para enviar (GeoLocation) a -> TourPersistenceMapper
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
