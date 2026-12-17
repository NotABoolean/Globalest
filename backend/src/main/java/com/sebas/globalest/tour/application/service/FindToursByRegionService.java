package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class FindToursByRegionService implements FindToursByRegionUseCase {

    public static final int MAX_LIMIT = 100;

    private final TourRepository tourRepository;

    public FindToursByRegionService(TourRepository tourRepository) {
        this.tourRepository = tourRepository;
    }

    // findNearby, se nutre de GeoRadiusQuery y TourRepository para enviar (List<TourWithDistance>) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public List<TourWithDistance> findNearby(GeoRadiusQuery query, int limit) {
        Objects.requireNonNull(query, "La consulta geoespacial por radio es obligatoria.");
        validateLimit(limit);
        return tourRepository.findWithinRadius(query, limit);
    }

    // findInBoundingBox, se nutre de GeoBoundingBox y TourRepository para enviar (List<Tour>) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public List<Tour> findInBoundingBox(GeoBoundingBox box, int limit) {
        Objects.requireNonNull(box, "El área del mapa (Bounding Box) es obligatoria.");
        validateLimit(limit);
        return tourRepository.findWithinBoundingBox(box, limit);
    }

    @Override
    public List<Tour> findByAuthorId(UUID authorId, int limit) {
        Objects.requireNonNull(authorId, "El identificador del autor es obligatorio.");
        validateLimit(limit);
        return tourRepository.findByAuthorId(authorId, limit);
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite de resultados debe estar entre 1 y 100.");
        }
    }
}
