package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.model.AuthorCancellationPolicy;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;
import com.sebas.globalest.tour.domain.port.in.WithdrawTourUseCase;
import com.sebas.globalest.tour.domain.port.out.TourBookingsPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que retira un tour.
 *
 * <p>Para qué sirve: lo quita del mapa, de las búsquedas y de su ficha, y cancela las reservas que
 * quedaban por hacer. Las ya hechas se conservan en el historial de cada viajero.
 *
 * <p>Por dentro: cuándo se puede lo decide AuthorCancellationPolicy, salvo al cerrar la cuenta, que no espera.
 * Todo va en una transacción: o se retira y se cancela, o no pasa nada.
 */
@Service
public class WithdrawTourService implements WithdrawTourUseCase {

    private final TourRepository tourRepository;
    private final TourBookingsPort tourBookings;
    private final Clock clock;

    public WithdrawTourService(TourRepository tourRepository, TourBookingsPort tourBookings, Clock clock) {
        this.tourRepository = tourRepository;
        this.tourBookings = tourBookings;
        this.clock = clock;
    }

    // withdraw, se nutre de TourRepository, AuthorCancellationPolicy, TourBookingsPort y Clock para enviar (void) a -> TourController (vía WithdrawTourUseCase)
    @Override
    @Transactional
    public void withdraw(UUID tourId, UUID requesterId, ForceMajeure forceMajeure) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        Objects.requireNonNull(requesterId, "El identificador del solicitante es obligatorio.");

        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));
        if (!tour.getAuthorId().equals(requesterId)) {
            throw new TourOwnershipRequiredException("Solo el autor del tour puede retirarlo.");
        }

        Instant now = Instant.now(clock);
        List<TourOccurrence> departures = retire(tourId, now);
        Map<UUID, Integer> reserved = tourRepository.countReservedSeatsByOccurrence(tourId);
        AuthorCancellationPolicy.checkWithdrawal(
                departures.stream()
                        .map(departure -> new TourOccurrenceAvailability(
                                departure, reserved.getOrDefault(departure.id(), 0)))
                        .toList(),
                forceMajeure,
                now
        );
        cancelUpcoming(departures, CancellationReason.TOUR_WITHDRAWN, forceMajeure, now);
    }

    @Override
    @Transactional
    public void withdrawOnAccountClosure(UUID tourId) {
        Instant now = Instant.now(clock);
        cancelUpcoming(retire(tourId, now), CancellationReason.ACCOUNT_CLOSED, null, now);
    }

    /**
     * Retira el tour y devuelve sus salidas. A partir de aquí nadie puede reservarlas.
     *
     * <p>El orden importa. Una reserva bloquea primero la salida y después el tour; si aquí se hiciera al revés,
     * podrían esperarse la una a la otra para siempre. Marcar el tour espera a las reservas a medias.
     */
    private List<TourOccurrence> retire(UUID tourId, Instant now) {
        tourRepository.lockOccurrences(tourId);
        tourRepository.markDeleted(tourId, now);
        return tourRepository.findOccurrencesByTourId(tourId);
    }

    private void cancelUpcoming(
            List<TourOccurrence> departures,
            CancellationReason reason,
            ForceMajeure forceMajeure,
            Instant now
    ) {
        List<UUID> upcoming = departures.stream()
                .filter(departure -> departure.startsAt().isAfter(now))
                .map(TourOccurrence::id)
                .toList();
        tourRepository.cancelOccurrences(upcoming, reason, forceMajeure, now);
        tourBookings.cancelBookingsOf(upcoming, reason, forceMajeure == null ? null : forceMajeure.category(), now);
    }
}
