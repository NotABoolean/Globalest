package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.OccurrenceNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.model.AuthorCancellationPolicy;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.port.in.CancelDepartureUseCase;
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
 * Qué es: el servicio que cancela una salida de un tour.
 *
 * <p>Para qué sirve: el autor puede quitar un día sin retirar el tour entero. Sus reservas se cancelan.
 *
 * <p>Por dentro: cuándo se puede lo decide AuthorCancellationPolicy. Todo va en una transacción: o se cancela la
 * salida con sus reservas, o no pasa nada.
 */
@Service
public class CancelDepartureService implements CancelDepartureUseCase {

    private final TourRepository tourRepository;
    private final TourBookingsPort tourBookings;
    private final Clock clock;

    public CancelDepartureService(TourRepository tourRepository, TourBookingsPort tourBookings, Clock clock) {
        this.tourRepository = tourRepository;
        this.tourBookings = tourBookings;
        this.clock = clock;
    }

    // cancel, se nutre de TourRepository, AuthorCancellationPolicy, TourBookingsPort y Clock para enviar (void) a -> TourController (vía CancelDepartureUseCase)
    @Override
    @Transactional
    public void cancel(UUID tourId, UUID occurrenceId, UUID requesterId, ForceMajeure forceMajeure) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        Objects.requireNonNull(occurrenceId, "El identificador de la salida es obligatorio.");
        Objects.requireNonNull(requesterId, "El identificador del solicitante es obligatorio.");

        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));
        if (!tour.getAuthorId().equals(requesterId)) {
            throw new TourOwnershipRequiredException("Solo el autor del tour puede cancelar sus salidas.");
        }

        // Bloquear antes de contar: así nadie reserva entre que se cuentan las plazas y se cancela.
        TourOccurrence departure = tourRepository.lockOccurrence(tourId, occurrenceId)
                .orElseThrow(() -> new OccurrenceNotFoundException(occurrenceId));
        int reservedSeats = tourRepository.countReservedSeatsByOccurrence(tourId).getOrDefault(occurrenceId, 0);
        Instant now = Instant.now(clock);
        AuthorCancellationPolicy.checkDeparture(departure, reservedSeats, forceMajeure, now);

        List<UUID> ids = List.of(occurrenceId);
        tourRepository.cancelOccurrences(ids, CancellationReason.DEPARTURE_CANCELLED, forceMajeure, now);
        tourBookings.cancelBookingsOf(
                ids, CancellationReason.DEPARTURE_CANCELLED, forceMajeure == null ? null : forceMajeure.category(), now
        );
    }
}
