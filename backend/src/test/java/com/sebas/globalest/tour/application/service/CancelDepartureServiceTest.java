package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.ForceMajeureRequiredException;
import com.sebas.globalest.tour.domain.exception.OccurrenceNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.port.out.TourBookingsPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CancelDepartureServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final UUID TOUR_ID = UuidV7.generate();
    private static final UUID AUTHOR_ID = UuidV7.generate();
    private static final TourOccurrence DEPARTURE = new TourOccurrence(
            UuidV7.generate(), TOUR_ID, LocalDate.of(2026, 12, 28), LocalTime.of(10, 0), LocalTime.of(12, 0), 5,
            ZoneOffset.UTC
    );

    @Mock
    private TourRepository tourRepository;

    @Mock
    private TourBookingsPort tourBookings;

    @Mock
    private Tour tour;

    private CancelDepartureService service;

    @BeforeEach
    void setUp() {
        service = new CancelDepartureService(tourRepository, tourBookings, Clock.fixed(NOW, ZoneOffset.UTC));
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(tour.getAuthorId()).thenReturn(AUTHOR_ID);
    }

    @Test
    @DisplayName("Primero bloquea la salida y después cuenta las plazas: nadie puede reservar entre medias")
    void shouldLockBeforeCounting() {
        when(tourRepository.lockOccurrence(TOUR_ID, DEPARTURE.id())).thenReturn(Optional.of(DEPARTURE));
        when(tourRepository.countReservedSeatsByOccurrence(TOUR_ID)).thenReturn(Map.of(DEPARTURE.id(), 2));
        var weather = new ForceMajeure(CancellationCategory.WEATHER, "tormenta");

        service.cancel(TOUR_ID, DEPARTURE.id(), AUTHOR_ID, weather);

        List<UUID> ids = List.of(DEPARTURE.id());
        InOrder order = inOrder(tourRepository, tourBookings);
        order.verify(tourRepository).lockOccurrence(TOUR_ID, DEPARTURE.id());
        order.verify(tourRepository).countReservedSeatsByOccurrence(TOUR_ID);
        order.verify(tourRepository).cancelOccurrences(ids, CancellationReason.DEPARTURE_CANCELLED, weather, NOW);
        order.verify(tourBookings)
                .cancelBookingsOf(ids, CancellationReason.DEPARTURE_CANCELLED, CancellationCategory.WEATHER, NOW);
    }

    @Test
    @DisplayName("Sin causa mayor, a dos días y con reservas, no cambia nada")
    void shouldChangeNothingWhenRefused() {
        when(tourRepository.lockOccurrence(TOUR_ID, DEPARTURE.id())).thenReturn(Optional.of(DEPARTURE));
        when(tourRepository.countReservedSeatsByOccurrence(TOUR_ID)).thenReturn(Map.of(DEPARTURE.id(), 2));

        assertThatThrownBy(() -> service.cancel(TOUR_ID, DEPARTURE.id(), AUTHOR_ID, null))
                .isInstanceOf(ForceMajeureRequiredException.class);

        verify(tourRepository, never()).cancelOccurrences(any(), any(), any(), any());
        verifyNoInteractions(tourBookings);
    }

    @Test
    @DisplayName("Quien no es el autor no llega a bloquear la salida")
    void shouldRejectAnyoneElse() {
        assertThatThrownBy(() -> service.cancel(TOUR_ID, DEPARTURE.id(), UuidV7.generate(), null))
                .isInstanceOf(TourOwnershipRequiredException.class);

        verify(tourRepository, never()).lockOccurrence(any(), any());
    }

    @Test
    @DisplayName("Una salida que no existe, o ya cancelada, es un 404")
    void shouldFailWhenDepartureIsMissing() {
        when(tourRepository.lockOccurrence(TOUR_ID, DEPARTURE.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancel(TOUR_ID, DEPARTURE.id(), AUTHOR_ID, null))
                .isInstanceOf(OccurrenceNotFoundException.class);
    }
}
