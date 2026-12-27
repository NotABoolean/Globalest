package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Qué es: la puerta de entrada para buscar tours.
 *
 * <p>Para qué sirve: define qué búsquedas existen, sin decir cómo se hacen.
 *
 * <p>Por dentro: la implementa FindToursByRegionService.
 */
public interface FindToursByRegionUseCase {
    List<TourWithDistance> findNearby(GeoRadiusQuery query, int limit);
    List<TourWithDistance> findNearby(GeoRadiusQuery query, TourSearchFilter filter, int limit);
    List<Tour> findInBoundingBox(GeoBoundingBox box, int limit);
    List<Tour> findInBoundingBox(GeoBoundingBox box, TourSearchFilter filter, int limit);
    /**
     * Los pines de una zona, de más a menos importante. A diferencia de findInBoundingBox, cuenta solo el
     * lugar de encuentro, que es donde se dibuja el pin.
     */
    TourPins findPins(GeoBoundingBox box, TourSearchFilter filter, int limit);
    List<Tour> searchGlobal(TourSearchFilter filter, int limit);
    List<Tour> findByAuthorId(UUID authorId, int limit);
    Map<UUID, TourAuthor> resolveAuthors(Collection<UUID> authorIds);
}
