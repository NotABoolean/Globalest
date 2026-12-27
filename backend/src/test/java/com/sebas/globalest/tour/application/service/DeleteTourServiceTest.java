package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.model.Tour;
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
import java.time.ZoneOffset;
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
class DeleteTourServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final UUID TOUR_ID = UuidV7.generate();
    private static final UUID AUTHOR_ID = UuidV7.generate();

    @Mock
    private TourRepository tourRepository;

    @Mock
    private TourBookingsPort tourBookings;

    @Mock
    private Tour tour;

    private DeleteTourService service;

    @BeforeEach
    void setUp() {
        service = new DeleteTourService(tourRepository, tourBookings, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("El autor elimina su tour: primero se retira y después se cancelan las reservas")
    void shouldRemoveTheTourBeforeCancellingItsBookings() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(tour.getAuthorId()).thenReturn(AUTHOR_ID);

        service.delete(TOUR_ID, AUTHOR_ID);

        InOrder order = inOrder(tourRepository, tourBookings);
        order.verify(tourRepository).markDeleted(TOUR_ID, NOW);
        order.verify(tourBookings).cancelUpcoming(TOUR_ID, NOW);
    }

    @Test
    @DisplayName("Nadie puede eliminar el tour de otra persona")
    void shouldRejectAnyoneElse() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(tour.getAuthorId()).thenReturn(AUTHOR_ID);

        assertThatThrownBy(() -> service.delete(TOUR_ID, UuidV7.generate()))
                .isInstanceOf(TourOwnershipRequiredException.class);

        verify(tourRepository, never()).markDeleted(any(), any());
        verifyNoInteractions(tourBookings);
    }

    @Test
    @DisplayName("Un tour que no existe, o ya eliminado, es un 404")
    void shouldFailWhenTourIsMissing() {
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(TOUR_ID, AUTHOR_ID)).isInstanceOf(TourNotFoundException.class);
        verifyNoInteractions(tourBookings);
    }
}
