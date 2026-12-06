package com.sebas.globalest.tour.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeoLocationTest {

    @ParameterizedTest(name = "Coordenadas válidas: lat={0}, lon={1}")
    @CsvSource({
            "0, 0",                     // Ecuador y Greenwich
            "90, 180",                  // Límite máximo exacto
            "-90, -180",                // Límite mínimo exacto
            "40.416775, -3.703790",     // Madrid (NO: lat+, lon-)
            "35.6762, 139.6503",        // Tokio (NE: lat+, lon+)
            "-33.8688, 151.2093",       // Sídney (SE: lat-, lon+)
            "-34.6037, -58.3816"        // Buenos Aires (SO: lat-, lon-)
    })
    @DisplayName("Debe crear GeoLocation válido en los límites exactos y en los 4 cuadrantes")
    void shouldCreateValidGeoLocation(BigDecimal lat, BigDecimal lon) {
        var location = new GeoLocation(lat, lon);

        assertThat(location.latitude()).isEqualByComparingTo(lat);
        assertThat(location.longitude()).isEqualByComparingTo(lon);
    }

    @ParameterizedTest(name = "Latitud inválida: lat={0}, lon={1}")
    @CsvSource({
            "90.000001, 0",     // Justo por encima del límite superior
            "-90.000001, 0",    // Justo por debajo del límite inferior
            "91, 10",
            "-91, -10",
            "150, 40"           // Error clásico: pasar (lon, lat) invertidos
    })
    @DisplayName("Debe rechazar latitudes fuera de [-90, 90]")
    void shouldRejectOutOfRangeLatitude(BigDecimal invalidLat, BigDecimal validLon) {
        assertThatThrownBy(() -> new GeoLocation(invalidLat, validLon))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("latitud debe estar entre -90 y 90");
    }

    @ParameterizedTest(name = "Longitud inválida: lat={0}, lon={1}")
    @CsvSource({
            "0, 180.000001",    // Justo por encima del límite superior
            "0, -180.000001",   // Justo por debajo del límite inferior
            "40, 181",
            "-40, -181"
    })
    @DisplayName("Debe rechazar longitudes fuera de [-180, 180]")
    void shouldRejectOutOfRangeLongitude(BigDecimal validLat, BigDecimal invalidLon) {
        assertThatThrownBy(() -> new GeoLocation(validLat, invalidLon))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("longitud debe estar entre -180 y 180");
    }

    @ParameterizedTest(name = "Nulos: lat={0}, lon={1}")
    @MethodSource("nullCoordinatesProvider")
    @DisplayName("Debe rechazar coordenadas cuando latitud o longitud son nulas")
    void shouldRejectNullCoordinates(BigDecimal lat, BigDecimal lon) {
        assertThatThrownBy(() -> new GeoLocation(lat, lon))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no pueden ser nulas");
    }

    static Stream<Arguments> nullCoordinatesProvider() {
        return Stream.of(
                Arguments.of(null, BigDecimal.ZERO),
                Arguments.of(BigDecimal.ZERO, null),
                Arguments.of(null, null)
        );
    }

    @Test
    @DisplayName("Debe considerar iguales dos coordenadas equivalentes con distinta escala decimal")
    void shouldConsiderEqualLocationsWithDifferentTrailingZeros() {
        var loc1 = new GeoLocation(new BigDecimal("40.5"), new BigDecimal("-3.7"));
        var loc2 = new GeoLocation(new BigDecimal("40.500000"), new BigDecimal("-3.7000"));

        assertThat(loc1).isEqualTo(loc2);
        assertThat(loc1).hasSameHashCodeAs(loc2);
    }
}