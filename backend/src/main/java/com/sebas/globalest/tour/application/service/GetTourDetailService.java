package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GetTourDetailService implements GetTourDetailUseCase {

    private final TourCachePort tourCachePort;
    private final TourRepository tourRepository;
    private final TourHistoryPort tourHistoryPort;
    private final Clock clock;

    public GetTourDetailService(
            TourCachePort tourCachePort,
            TourRepository tourRepository,
            TourHistoryPort tourHistoryPort,
            Clock clock
    ) {
        this.tourCachePort = tourCachePort;
        this.tourRepository = tourRepository;
        this.tourHistoryPort = tourHistoryPort;
        this.clock = clock;
    }

    // getById, se nutre de TourCachePort, TourRepository, TourHistoryPort, Clock y ViewerId para enviar (Tour) a -> TourController (vía GetTourDetailUseCase)
    @Override
    public Tour getById(UUID tourId, ViewerId viewer) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");

        Tour tour = tourCachePort.getById(tourId).orElseGet(() -> {
            Tour loaded = tourRepository.findById(tourId)
                    .orElseThrow(() -> new TourNotFoundException(tourId));
            tourCachePort.put(loaded);
            return loaded;
        });

        if (viewer != null) {
            tourHistoryPort.recordView(viewer, tour.getId(), Instant.now(clock));
        }

        return tour;
    }
}
