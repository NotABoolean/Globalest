package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

import java.util.List;
import java.util.UUID;

public interface FindToursByRegionUseCase {
    List<TourWithDistance> findNearby(GeoRadiusQuery query, int limit);
    List<Tour> findInBoundingBox(GeoBoundingBox box, int limit);
    List<Tour> findByAuthorId(UUID authorId, int limit);
}
