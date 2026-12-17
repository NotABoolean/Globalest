package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

import java.util.List;

public interface FindToursByRegionUseCase {
    List<TourWithDistance> findNearby(GeoRadiusQuery query, int limit);
    List<Tour> findInBoundingBox(GeoBoundingBox box, int limit);
}
