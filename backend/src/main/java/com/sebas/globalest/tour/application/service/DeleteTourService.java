package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.port.in.DeleteTourUseCase;
import com.sebas.globalest.tour.domain.port.out.TourBookingsPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que elimina un tour.
 *
 * <p>Para qué sirve: lo quita del mapa, de las búsquedas y de su ficha, y cancela las reservas que
 * quedaban por hacer. Las ya hechas se conservan en el historial de cada viajero.
 *
 * <p>Por dentro: todo va en una transacción: o se elimina y se cancela, o no pasa nada.
 */
@Service
public class DeleteTourService implements DeleteTourUseCase {

    private final TourRepository tourRepository;
    private final TourBookingsPort tourBookings;
    private final Clock clock;

    public DeleteTourService(TourRepository tourRepository, TourBookingsPort tourBookings, Clock clock) {
        this.tourRepository = tourRepository;
        this.tourBookings = tourBookings;
        this.clock = clock;
    }

    // delete, se nutre de TourRepository, TourBookingsPort y Clock para enviar (void) a -> TourController (vía DeleteTourUseCase)
    @Override
    @Transactional
    public void delete(UUID tourId, UUID requesterId) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        Objects.requireNonNull(requesterId, "El identificador del solicitante es obligatorio.");

        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));
        if (!tour.getAuthorId().equals(requesterId)) {
            throw new TourOwnershipRequiredException("Solo el autor del tour puede eliminarlo.");
        }

        Instant now = Instant.now(clock);
        // El orden importa. Marcarlo primero espera a las reservas que se estén guardando en este momento
        // e impide que entren más. Si se cancelara antes, una podría colarse entre los dos pasos.
        tourRepository.markDeleted(tourId, now);
        List<UUID> upcoming = tourRepository.findOccurrencesByTourId(tourId).stream()
                .filter(departure -> departure.startsAt().isAfter(now))
                .map(TourOccurrence::id)
                .toList();
        tourBookings.cancelBookingsOf(upcoming, CancellationReason.TOUR_WITHDRAWN, null, now);
    }
}
