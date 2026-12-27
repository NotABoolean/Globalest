package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TourPersistenceMapperTest {

    @Test
    @DisplayName("Debe mapear GeoLocation (lat, lon) a JTS Point (X=lon, Y=lat) con SRID 4326")
    void shouldMapGeoLocationToPointWithCorrectAxisOrderAndSrid() {
        var madrid = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

        var point = TourPersistenceMapper.toPoint(madrid);

        assertThat(point).isNotNull();
        assertThat(point.getSRID()).isEqualTo(4326);
        assertThat(point.getX()).isEqualTo(-3.703790); // Longitud = X
        assertThat(point.getY()).isEqualTo(40.416775); // Latitud  = Y
    }

    @Test
    @DisplayName("Debe mapear JTS Point (X=lon, Y=lat) de vuelta a GeoLocation (lat, lon)")
    void shouldMapPointToGeoLocationWithCorrectAxisOrder() {
        var factory = new GeometryFactory(new PrecisionModel(), 4326);
        var point = factory.createPoint(new Coordinate(-3.703790, 40.416775));

        var location = TourPersistenceMapper.toDomain(point);

        assertThat(location).isNotNull();
        assertThat(location.latitude()).isEqualByComparingTo("40.416775");
        assertThat(location.longitude()).isEqualByComparingTo("-3.703790");
    }

    @Test
    @DisplayName("Ida y vuelta (Domain -> Point -> Domain) debe conservar exactamente las coordenadas")
    void shouldPreserveCoordinatesOnRoundTrip() {
        var original = new GeoLocation(new BigDecimal("-33.8688"), new BigDecimal("151.2093"));

        var point = TourPersistenceMapper.toPoint(original);
        var result = TourPersistenceMapper.toDomain(point);

        assertThat(result).isEqualTo(original);
    }

    @Test
    @DisplayName("Debe devolver null de forma segura cuando la entrada sea null")
    void shouldReturnNullWhenInputIsNull() {
        assertThat(TourPersistenceMapper.toPoint(null)).isNull();
        assertThat(TourPersistenceMapper.toDomain((org.locationtech.jts.geom.Point) null)).isNull();
        assertThat(TourPersistenceMapper.toEntity(null)).isNull();
        assertThat(TourPersistenceMapper.toDomain((TourJpaEntity) null)).isNull();
    }

    @Test
    @DisplayName("Ida y vuelta (Tour -> TourJpaEntity -> Tour) debe conservar todos los campos")
    void shouldPreserveAllTourFieldsOnRoundTrip() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        Instant createdAt = Instant.parse("2026-12-17T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-12-17T10:30:00Z");
        Tour original = new Tour(
                tourId,
                authorId,
                AuthorRole.COMPANY,
                "Tour Palacio Real",
                "Visita cultural guiada",
                new BigDecimal("24.50"),
                Duration.ofMinutes(150),
                new GeoLocation(new BigDecimal("40.417955"), new BigDecimal("-3.714312")),
                20,
                true,
                createdAt,
                updatedAt
        );

        TourJpaEntity entity = TourPersistenceMapper.toEntity(original);
        Tour mapped = TourPersistenceMapper.toDomain(entity);

        assertThat(entity).isNotNull();
        assertThat(entity.getVersion()).isNull();
        assertThat(entity.getDurationSeconds()).isEqualTo(9000L);
        assertThat(mapped).isNotNull();
        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getAuthorId()).isEqualTo(original.getAuthorId());
        assertThat(mapped.getAuthorRole()).isEqualTo(original.getAuthorRole());
        assertThat(mapped.getName()).isEqualTo(original.getName());
        assertThat(mapped.getDescription()).isEqualTo(original.getDescription());
        assertThat(mapped.getPrice()).isEqualByComparingTo(original.getPrice());
        assertThat(mapped.getDuration()).isEqualTo(original.getDuration());
        assertThat(mapped.getLocation()).isEqualTo(original.getLocation());
        assertThat(mapped.getCapacity()).isEqualTo(original.getCapacity());
        assertThat(mapped.isPromoted()).isTrue();
        assertThat(mapped.getCreatedAt()).isEqualTo(original.getCreatedAt());
        assertThat(mapped.getUpdatedAt()).isEqualTo(original.getUpdatedAt());
    }
}