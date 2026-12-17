package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TourRepository {
    Tour save(Tour tour);
    Optional<Tour> findById(UUID id);
    List<Tour> findAllByIds(List<UUID> ids);
    List<TourWithDistance> findWithinRadius(GeoRadiusQuery query, int limit);
    List<Tour> findWithinBoundingBox(GeoBoundingBox box, int limit);
}
