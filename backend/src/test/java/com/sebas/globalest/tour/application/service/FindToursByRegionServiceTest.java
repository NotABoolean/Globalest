package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FindToursByRegionServiceTest {

    private static final GeoLocation MADRID = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

    @Mock
    private TourRepository tourRepository;

    @InjectMocks
    private FindToursByRegionService service;

    @Test
    @DisplayName("Consultas válidas por radio y bounding box deben delegar en TourRepository")
    void shouldDelegateValidSpatialQueriesToRepository() {
        Tour tour = Tour.create(
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                "Paseo Madrid",
                "Centro",
                BigDecimal.ZERO,
                Duration.ofHours(1),
                MADRID,
                10,
                false,
                Instant.parse("2026-12-17T12:00:00Z")
        );
        var radiusQuery = new GeoRadiusQuery(MADRID, 3000.0);
        var box = new GeoBoundingBox(
                new BigDecimal("40.3"), new BigDecimal("-3.8"),
                new BigDecimal("40.5"), new BigDecimal("-3.6")
        );

        when(tourRepository.findWithinRadius(radiusQuery, 20))
                .thenReturn(List.of(new TourWithDistance(tour, 150.0)));
        when(tourRepository.findWithinBoundingBox(box, 10))
                .thenReturn(List.of(tour));

        assertThat(service.findNearby(radiusQuery, 20)).hasSize(1);
        assertThat(service.findInBoundingBox(box, 10)).containsExactly(tour);
        verify(tourRepository).findWithinRadius(radiusQuery, 20);
        verify(tourRepository).findWithinBoundingBox(box, 10);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 101})
    @DisplayName("Debe rechazar límites fuera del rango 1..100")
    void shouldRejectInvalidLimits(int invalidLimit) {
        var radiusQuery = new GeoRadiusQuery(MADRID, 1000.0);
        var box = new GeoBoundingBox(
                new BigDecimal("40.3"), new BigDecimal("-3.8"),
                new BigDecimal("40.5"), new BigDecimal("-3.6")
        );

        assertThatThrownBy(() -> service.findNearby(radiusQuery, invalidLimit))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findInBoundingBox(box, invalidLimit))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(tourRepository);
    }

    @Test
    @DisplayName("Debe rechazar consultas espaciales nulas")
    void shouldRejectNullSpatialQueries() {
        assertThatThrownBy(() -> service.findNearby(null, 10))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.findInBoundingBox(null, 10))
                .isInstanceOf(NullPointerException.class);
        verifyNoInteractions(tourRepository);
    }
}
