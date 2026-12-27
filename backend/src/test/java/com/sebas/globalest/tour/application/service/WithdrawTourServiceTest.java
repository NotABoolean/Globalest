package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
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
class WithdrawTourServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final UUID TOUR_ID = UuidV7.generate();
    private static final UUID AUTHOR_ID = UuidV7.generate();

    @Mock
    private TourRepository tourRepository;

    @Mock
    private TourBookingsPort tourBookings;

    @Mock
    private Tour tour;

    private WithdrawTourService service;

    @BeforeEach
    void setUp() {
        service = new WithdrawTourService(tourRepository, tourBookings, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("El autor retira su tour: se bloquean sus salidas, se retira y se cancela lo que no ha empezado")
    void shouldRemoveTheTourBeforeCancellingItsBookings() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(tour.getAuthorId()).thenReturn(AUTHOR_ID);
        TourOccurrence started = departure(LocalTime.of(10, 0)); // empieza justo ahora
        TourOccurrence upcoming = departure(LocalTime.of(10, 1));
        var safety = new ForceMajeure(CancellationCategory.SAFETY, null);
        when(tourRepository.findOccurrencesByTourId(TOUR_ID)).thenReturn(List.of(started, upcoming));

        service.withdraw(TOUR_ID, AUTHOR_ID, safety);

        InOrder order = inOrder(tourRepository, tourBookings);
        order.verify(tourRepository).lockOccurrences(TOUR_ID);
        order.verify(tourRepository).markDeleted(TOUR_ID, NOW);
        order.verify(tourRepository)
                .cancelOccurrences(List.of(upcoming.id()), CancellationReason.TOUR_WITHDRAWN, safety, NOW);
        order.verify(tourBookings).cancelBookingsOf(
                List.of(upcoming.id()), CancellationReason.TOUR_WITHDRAWN, CancellationCategory.SAFETY, NOW
        );
    }

    private static TourOccurrence departure(LocalTime start) {
        return new TourOccurrence(
                UuidV7.generate(), TOUR_ID, LocalDate.of(2026, 12, 26), start, LocalTime.of(12, 0), 5, ZoneOffset.UTC
        );
    }

    @Test
    @DisplayName("Nadie puede retirar el tour de otra persona")
    void shouldRejectAnyoneElse() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(tour.getAuthorId()).thenReturn(AUTHOR_ID);

        assertThatThrownBy(() -> service.withdraw(TOUR_ID, UuidV7.generate(), null))
                .isInstanceOf(TourOwnershipRequiredException.class);

        verify(tourRepository, never()).markDeleted(any(), any());
        verifyNoInteractions(tourBookings);
    }

    @Test
    @DisplayName("Un tour que no existe, o ya retirado, es un 404")
    void shouldFailWhenTourIsMissing() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.withdraw(TOUR_ID, AUTHOR_ID, null)).isInstanceOf(TourNotFoundException.class);
        verifyNoInteractions(tourBookings);
    }
}
