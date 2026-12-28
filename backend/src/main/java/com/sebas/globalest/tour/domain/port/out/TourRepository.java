package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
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
    /**
     * Las salidas del tour, sin las canceladas.
     */
    List<TourOccurrence> findOccurrencesByTourId(UUID tourId);
    /**
     * Busca una salida del tour y la bloquea hasta que acabe la transacción: mientras tanto nadie puede
     * reservarla. No encuentra las canceladas.
     */
    Optional<TourOccurrence> lockOccurrence(UUID tourId, UUID occurrenceId);
    /**
     * Bloquea todas las salidas del tour hasta que acabe la transacción, siempre en el mismo orden.
     */
    void lockOccurrences(UUID tourId);
    /**
     * Marca las salidas como canceladas y guarda el motivo. forceMajeure es null si no se alegó.
     */
    void cancelOccurrences(
            Collection<UUID> occurrenceIds,
            CancellationReason reason,
            ForceMajeure forceMajeure,
            Instant now
    );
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
