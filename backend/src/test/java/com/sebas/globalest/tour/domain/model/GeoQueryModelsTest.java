package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeoQueryModelsTest {

    private static final GeoLocation MADRID = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

    @Test
    @DisplayName("GeoRadiusQuery debe aceptar radios positivos hasta 100000 metros")
    void shouldAcceptValidGeoRadiusQuery() {
        var query = new GeoRadiusQuery(MADRID, 5000.0);
        var maxQuery = new GeoRadiusQuery(MADRID, GeoRadiusQuery.MAX_RADIUS_METERS);

        assertThat(query.center()).isEqualTo(MADRID);
        assertThat(query.radiusMeters()).isEqualTo(5000.0);
        assertThat(maxQuery.radiusMeters()).isEqualTo(100_000.0);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, 100_000.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    @DisplayName("GeoRadiusQuery debe rechazar radios inválidos")
    void shouldRejectInvalidRadius(double invalidRadius) {
        assertThatThrownBy(() -> new GeoRadiusQuery(MADRID, invalidRadius))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("GeoRadiusQuery debe rechazar centro nulo")
    void shouldRejectNullCenter() {
        assertThatThrownBy(() -> new GeoRadiusQuery(null, 1000.0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("GeoBoundingBox debe aceptar rangos válidos y normalizar ceros")
    void shouldAcceptValidGeoBoundingBox() {
        var box = new GeoBoundingBox(
                new BigDecimal("40.3000"),
                new BigDecimal("-3.8000"),
                new BigDecimal("40.5000"),
                new BigDecimal("-3.6000")
        );

        assertThat(box.minLat()).isEqualTo(new BigDecimal("40.3"));
        assertThat(box.minLon()).isEqualTo(new BigDecimal("-3.8"));
        assertThat(box.maxLat()).isEqualTo(new BigDecimal("40.5"));
        assertThat(box.maxLon()).isEqualTo(new BigDecimal("-3.6"));
    }

    @Test
    @DisplayName("GeoBoundingBox debe rechazar coordenadas invertidas, fuera de rango o nulas")
    void shouldRejectInvalidGeoBoundingBox() {
        assertThatThrownBy(() -> new GeoBoundingBox(
                new BigDecimal("41"), new BigDecimal("-3"),
                new BigDecimal("40"), new BigDecimal("-2")
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new GeoBoundingBox(
                new BigDecimal("40"), new BigDecimal("-2"),
                new BigDecimal("41"), new BigDecimal("-3")
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new GeoBoundingBox(
                new BigDecimal("-91"), new BigDecimal("-3"),
                new BigDecimal("40"), new BigDecimal("-2")
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new GeoBoundingBox(
                null, new BigDecimal("-3"),
                new BigDecimal("40"), new BigDecimal("-2")
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("ViewerId debe validar ids no nulos para usuarios autenticados e invitados")
    void shouldValidateViewerIdImplementations() {
        var authId = UuidV7.generate();
        var guestId = UuidV7.generate();

        ViewerId authViewer = new ViewerId.AuthenticatedViewer(authId);
        ViewerId guestViewer = new ViewerId.GuestViewer(guestId);

        assertThat(authViewer.id()).isEqualTo(authId);
        assertThat(guestViewer.id()).isEqualTo(guestId);
        assertThatThrownBy(() -> new ViewerId.AuthenticatedViewer(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ViewerId.GuestViewer(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("TourWithDistance debe validar tour no nulo y distancia finita no negativa")
    void shouldValidateTourWithDistance() {
        Tour tour = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour",
                "Descripción",
                BigDecimal.TEN,
                Duration.ofHours(2),
                MADRID,
                10,
                true,
                Instant.parse("2026-12-17T12:00:00Z")
        );

        var result = new TourWithDistance(tour, 0.0);
        assertThat(result.tour()).isEqualTo(tour);
        assertThat(result.distanceMeters()).isEqualTo(0.0);

        assertThatThrownBy(() -> new TourWithDistance(null, 10.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TourWithDistance(tour, -0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TourWithDistance(tour, Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
