package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;
import com.sebas.globalest.tour.domain.port.in.ManageTourOccurrencesUseCase;
import com.sebas.globalest.tour.domain.port.out.TimeZoneResolver;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que gestiona los horarios de un tour.
 *
 * <p>Para qué sirve: permite añadir horarios y consultarlos.
 *
 * <p>Por dentro: para añadir comprueba que quien lo pide sea el autor del tour. Consultar está abierto
 * a todos.
 */
@Service
public class ManageTourOccurrencesService implements ManageTourOccurrencesUseCase {

    private final TourRepository tourRepository;
    private final TimeZoneResolver timeZoneResolver;
    private final Clock clock;

    public ManageTourOccurrencesService(
            TourRepository tourRepository,
            TimeZoneResolver timeZoneResolver,
            Clock clock
    ) {
        this.tourRepository = tourRepository;
        this.timeZoneResolver = timeZoneResolver;
        this.clock = clock;
    }

    @Override
    @Transactional
    public TourOccurrence addOccurrence(
            UUID tourId,
            UUID requesterId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity
    ) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        Objects.requireNonNull(requesterId, "El identificador del solicitante es obligatorio.");

        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));

        if (!tour.getAuthorId().equals(requesterId)) {
            throw new AccessDeniedException("Solo el autor del tour puede añadir horarios.");
        }

        TourOccurrence occurrence = TourOccurrence.create(
                tourId,
                date,
                startTime,
                endTime,
                capacity,
                timeZoneResolver.zoneAt(tour.getLocation()),
                Instant.now(clock)
        );
        return tourRepository.saveOccurrence(occurrence);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourOccurrenceAvailability> listOccurrences(UUID tourId) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        if (tourRepository.findById(tourId).isEmpty()) {
            throw new TourNotFoundException(tourId);
        }
        Map<UUID, Integer> reserved = tourRepository.countReservedSeatsByOccurrence(tourId);
        return tourRepository.findOccurrencesByTourId(tourId).stream()
                .map(o -> new TourOccurrenceAvailability(o, reserved.getOrDefault(o.id(), 0)))
                .toList();
    }
}
