package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para guardar y buscar tours.
 *
 * <p>Para qué sirve: el dominio no sabe que detrás hay PostgreSQL y PostGIS.
 *
 * <p>Por dentro: la implementa TourPostgresAdapter.
 */
public interface TourRepository {
    Tour save(Tour tour);
    Optional<Tour> findById(UUID id);
    default boolean existsById(UUID id) {
        return findById(id).isPresent();
    }
    List<Tour> findAllByIds(List<UUID> ids);
    List<Tour> findByAuthorId(UUID authorId, int limit);
    List<TourWithDistance> findWithinRadius(GeoRadiusQuery query, int limit);
    List<Tour> findWithinBoundingBox(GeoBoundingBox box, int limit);
    TourPins findPinsWithinBoundingBox(GeoBoundingBox box, int limit);
    List<Tour> findRecentForSearch(int limit);
    Map<UUID, TourAuthor> findAuthorsByIds(Collection<UUID> authorIds);
    TourOccurrence saveOccurrence(TourOccurrence occurrence);
    List<TourOccurrence> findOccurrencesByTourId(UUID tourId);
    /**
     * Plazas reservadas en cada salida del tour. Las salidas sin reservas no aparecen.
     */
    Map<UUID, Integer> countReservedSeatsByOccurrence(UUID tourId);
    /**
     * Retira el tour: a partir de aquí ninguna búsqueda lo encuentra. Lanza TourNotFoundException si ya
     * estaba retirado.
     */
    void markDeleted(UUID tourId, Instant now);
    /**
     * Borra del todo los tours ya retirados de un autor. De los que tienen reservas solo queda lo justo para
     * que el viajero sepa qué reservó. Devuelve los archivos de fotos que ya no usa nadie.
     */
    List<String> purgeDeletedByAuthor(UUID authorId);
}
