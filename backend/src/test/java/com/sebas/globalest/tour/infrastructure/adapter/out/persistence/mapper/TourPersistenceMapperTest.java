package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;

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
        assertThat(TourPersistenceMapper.toDomain(null)).isNull();
    }
}