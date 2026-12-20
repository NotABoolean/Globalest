package com.sebas.globalest.tour.infrastructure.adapter.out.timezone;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class TimeshapeTimeZoneResolverTest {

    // Compartido por todos los casos: cargar el mapa de zonas tarda unos segundos.
    private static final TimeshapeTimeZoneResolver RESOLVER = new TimeshapeTimeZoneResolver();

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "40.4168, -3.7038, Europe/Madrid",
            "28.1235, -15.4363, Atlantic/Canary",
            "35.0116, 135.7681, Asia/Tokyo",
            "-13.1631, -72.5450, America/Lima",
            "0, -30, Etc/GMT+2"
    })
    @DisplayName("Debe deducir la zona horaria de unas coordenadas, también en alta mar")
    void shouldResolveZone(BigDecimal latitude, BigDecimal longitude, String expected) {
        assertThat(RESOLVER.zoneAt(new GeoLocation(latitude, longitude)).getId()).isEqualTo(expected);
    }
}
