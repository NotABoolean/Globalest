package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que devuelve la ficha de un tour.
 *
 * <p>Para qué sirve: además de mostrarlo, apunta la visita para el historial de "vistos
 * recientemente".
 *
 * <p>Por dentro: lee el tour de PostgreSQL y anota la visita en Redis. Si Redis está caído, la ficha
 * se muestra igualmente.
 */
@Service
@Transactional(readOnly = true)
public class GetTourDetailService implements GetTourDetailUseCase {

    private final TourRepository tourRepository;
    private final TourHistoryPort tourHistoryPort;
    private final Clock clock;

    public GetTourDetailService(
            TourRepository tourRepository,
            TourHistoryPort tourHistoryPort,
            Clock clock
    ) {
        this.tourRepository = tourRepository;
        this.tourHistoryPort = tourHistoryPort;
        this.clock = clock;
    }

    // getById, se nutre de TourRepository, TourHistoryPort, Clock y ViewerId para enviar (Tour) a -> TourController (vía GetTourDetailUseCase)
    @Override
    public Tour getById(UUID tourId, ViewerId viewer) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");

        Tour tour = tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));

        if (viewer != null) {
            tourHistoryPort.recordView(viewer, tour.getId(), Instant.now(clock));
        }

        return tour;
    }

    @Override
    public Tour getPublicTour(UUID tourId) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        return tourRepository.findById(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));
    }
}
