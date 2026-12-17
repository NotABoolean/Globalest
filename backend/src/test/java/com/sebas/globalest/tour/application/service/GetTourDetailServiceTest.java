package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetTourDetailServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");

    @Mock
    private TourCachePort tourCachePort;

    @Mock
    private TourRepository tourRepository;

    @Mock
    private TourHistoryPort tourHistoryPort;

    private GetTourDetailService service;

    @BeforeEach
    void setUp() {
        service = new GetTourDetailService(
                tourCachePort,
                tourRepository,
                tourHistoryPort,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    @DisplayName("Cache hit debe devolver el tour sin consultar PostgreSQL y registrar visita de GuestViewer")
    void shouldReturnFromCacheWithoutQueryingDbAndRecordGuestView() {
        Tour tour = sampleTour();
        var guest = new ViewerId.GuestViewer(UuidV7.generate());
        when(tourCachePort.getById(tour.getId())).thenReturn(Optional.of(tour));

        Tour result = service.getById(tour.getId(), guest);

        assertThat(result).isSameAs(tour);
        verifyNoInteractions(tourRepository);
        verify(tourHistoryPort).recordView(guest, tour.getId(), FIXED_NOW);
    }

    @Test
    @DisplayName("Cache miss debe consultar PostgreSQL, poblar caché y registrar visita de AuthenticatedViewer")
    void shouldQueryDbPopulateCacheAndRecordAuthenticatedViewOnCacheMiss() {
        Tour tour = sampleTour();
        var authViewer = new ViewerId.AuthenticatedViewer(UuidV7.generate());
        when(tourCachePort.getById(tour.getId())).thenReturn(Optional.empty());
        when(tourRepository.findById(tour.getId())).thenReturn(Optional.of(tour));

        Tour result = service.getById(tour.getId(), authViewer);

        assertThat(result).isSameAs(tour);
        verify(tourCachePort).put(tour);
        verify(tourHistoryPort).recordView(authViewer, tour.getId(), FIXED_NOW);
    }

    @Test
    @DisplayName("Tour inexistente debe lanzar TourNotFoundException sin poblar caché ni historial")
    void shouldThrowTourNotFoundWithoutPopulatingCacheOrHistory() {
        UUID missingId = UuidV7.generate();
        var viewer = new ViewerId.AuthenticatedViewer(UuidV7.generate());
        when(tourCachePort.getById(missingId)).thenReturn(Optional.empty());
        when(tourRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(missingId, viewer))
                .isInstanceOf(TourNotFoundException.class);

        verifyNoInteractions(tourHistoryPort);
        org.mockito.Mockito.verify(tourCachePort, org.mockito.Mockito.never()).put(org.mockito.Mockito.any());
    }

    @Test
    @DisplayName("Viewer nulo debe devolver el tour sin interactuar con TourHistoryPort")
    void shouldReturnTourWithoutRecordingHistoryWhenViewerIsNull() {
        Tour tour = sampleTour();
        when(tourCachePort.getById(tour.getId())).thenReturn(Optional.of(tour));

        Tour result = service.getById(tour.getId(), null);

        assertThat(result).isSameAs(tour);
        verifyNoInteractions(tourHistoryPort);
    }

    private Tour sampleTour() {
        return Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Alcázar",
                "Descripción",
                new BigDecimal("15.00"),
                Duration.ofHours(2),
                new GeoLocation(new BigDecimal("40.948056"), new BigDecimal("-4.132500")),
                20,
                true,
                FIXED_NOW
        );
    }
}
