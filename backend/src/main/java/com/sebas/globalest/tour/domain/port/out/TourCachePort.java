package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.Tour;

import java.util.Optional;
import java.util.UUID;

public interface TourCachePort {
    Optional<Tour> getById(UUID id);
    void put(Tour tour);
    void evict(UUID id);
}
