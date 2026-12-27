package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourPin;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio de búsqueda de tours.
 *
 * <p>Para qué sirve: busca alrededor de un punto, dentro de un recuadro del mapa, en todo el mundo o
 * por autor.
 *
 * <p>Por dentro: PostgreSQL resuelve la parte geográfica y Java aplica después el filtro de texto
 * (palabras, categorías, autor).
 */
@Service
@Transactional(readOnly = true)
public class FindToursByRegionService implements FindToursByRegionUseCase {

    public static final int MAX_LIMIT = 100;
    // Un pin ocupa mucho menos que un tour entero, así que caben más.
    public static final int MAX_PINS = 300;
    // Como mucho se revisan 200 tours por búsqueda con texto. Límite conocido: si hay más, alguno que
    // encaje puede quedarse fuera.
    private static final int MAX_FILTER_CANDIDATES = 200;

    private final TourRepository tourRepository;

    public FindToursByRegionService(TourRepository tourRepository) {
        this.tourRepository = tourRepository;
    }

    // findNearby, se nutre de GeoRadiusQuery y TourRepository para enviar (List<TourWithDistance>) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public List<TourWithDistance> findNearby(GeoRadiusQuery query, int limit) {
        return findNearby(query, TourSearchFilter.empty(), limit);
    }

    /**
     * Busca tours alrededor de un punto. Sin texto, devuelve lo que diga PostgreSQL. Con texto, pide
     * más tours de los necesarios, porque el filtro descartará algunos, y se queda con los primeros
     * que encajen.
     */
    @Override
    public List<TourWithDistance> findNearby(GeoRadiusQuery query, TourSearchFilter filter, int limit) {
        Objects.requireNonNull(query, "La consulta geoespacial por radio es obligatoria.");
        validateLimit(limit);
        TourSearchFilter effectiveFilter = filter == null ? TourSearchFilter.empty() : filter;
        if (effectiveFilter.isEmpty()) {
            return tourRepository.findWithinRadius(query, limit);
        }

        int candidateLimit = computeCandidateLimit(limit);
        List<TourWithDistance> candidates = tourRepository.findWithinRadius(query, candidateLimit);
        if (candidates.isEmpty()) {
            return List.of();
        }
        Map<UUID, TourAuthor> authors = resolveAuthors(
                candidates.stream().map(item -> item.tour().getAuthorId()).distinct().toList()
        );
        return candidates.stream()
                .filter(item -> effectiveFilter.matches(item.tour(), usernameOf(authors.get(item.tour().getAuthorId()))))
                .limit(limit)
                .toList();
    }

    // findInBoundingBox, se nutre de GeoBoundingBox y TourRepository para enviar (List<Tour>) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public List<Tour> findInBoundingBox(GeoBoundingBox box, int limit) {
        return findInBoundingBox(box, TourSearchFilter.empty(), limit);
    }

    /**
     * Busca los tours que caen dentro del recuadro del mapa que se está viendo.
     */
    @Override
    public List<Tour> findInBoundingBox(GeoBoundingBox box, TourSearchFilter filter, int limit) {
        Objects.requireNonNull(box, "El área del mapa (Bounding Box) es obligatoria.");
        validateLimit(limit);
        TourSearchFilter effectiveFilter = filter == null ? TourSearchFilter.empty() : filter;
        if (effectiveFilter.isEmpty()) {
            return tourRepository.findWithinBoundingBox(box, limit);
        }

        int candidateLimit = computeCandidateLimit(limit);
        List<Tour> candidates = tourRepository.findWithinBoundingBox(box, candidateLimit);
        return applyFilter(candidates, effectiveFilter, limit);
    }

    /**
     * Sin texto, una sola consulta ligera. Con texto hacen falta la descripción y las paradas para
     * comparar, así que se piden tours enteros y se reducen a pines al final.
     */
    // findPins, se nutre de GeoBoundingBox, TourSearchFilter y TourRepository para enviar (TourPins) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public TourPins findPins(GeoBoundingBox box, TourSearchFilter filter, int limit) {
        Objects.requireNonNull(box, "El área del mapa (Bounding Box) es obligatoria.");
        if (limit < 1 || limit > MAX_PINS) {
            throw new IllegalArgumentException("El límite de pines debe estar entre 1 y 300.");
        }
        // Sin filtro de texto se baja directo a una sola consulta SQL ligera (hasta 300 pines).
        if (filter == null || filter.isEmpty()) {
            return tourRepository.findPinsWithinBoundingBox(box, limit);
        }

        // Con filtro de texto se traen hasta 200 tours completos para poder mirar descripción y
        // paradas en Java, y después se reducen a pines. El total reflejado es sobre esos candidatos.
        List<Tour> candidates = tourRepository.findWithinBoundingBox(box, MAX_FILTER_CANDIDATES);
        List<TourPin> matching = applyFilter(candidates, filter, MAX_FILTER_CANDIDATES).stream()
                .filter(tour -> box.contains(tour.getLocation()))
                .map(TourPin::from)
                .toList();
        return new TourPins(matching.stream().limit(limit).toList(), matching.size());
    }

    /**
     * Busca en todo el mundo, sin tener en cuenta la ubicación.
     */
    @Override
    public List<Tour> searchGlobal(TourSearchFilter filter, int limit) {
        validateLimit(limit);
        TourSearchFilter effectiveFilter = filter == null ? TourSearchFilter.empty() : filter;
        if (effectiveFilter.isEmpty()) {
            return tourRepository.findRecentForSearch(limit);
        }

        int candidateLimit = computeCandidateLimit(limit);
        List<Tour> candidates = tourRepository.findRecentForSearch(candidateLimit);
        return applyFilter(candidates, effectiveFilter, limit);
    }

    @Override
    public List<Tour> findByAuthorId(UUID authorId, int limit) {
        Objects.requireNonNull(authorId, "El identificador del autor es obligatorio.");
        validateLimit(limit);
        return tourRepository.findByAuthorId(authorId, limit);
    }

    /**
     * Busca el nombre y la foto de varios autores en una sola consulta. Pedirlos uno a uno haría una
     * consulta por cada tour.
     */
    @Override
    public Map<UUID, TourAuthor> resolveAuthors(Collection<UUID> authorIds) {
        if (authorIds == null || authorIds.isEmpty()) {
            return Map.of();
        }
        List<UUID> distinctIds = authorIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctIds.isEmpty()) {
            return Map.of();
        }
        return tourRepository.findAuthorsByIds(distinctIds);
    }

    /**
     * Se queda con los tours que cumplen el filtro de texto, hasta llegar al límite.
     */
    private List<Tour> applyFilter(List<Tour> candidates, TourSearchFilter filter, int limit) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        Map<UUID, TourAuthor> authors = resolveAuthors(
                candidates.stream().map(Tour::getAuthorId).distinct().toList()
        );
        return candidates.stream()
                .filter(tour -> filter.matches(tour, usernameOf(authors.get(tour.getAuthorId()))))
                .limit(limit)
                .toList();
    }

    /**
     * Cuántos tours traer antes de filtrar: cuatro veces los pedidos, con un mínimo de 100 y un máximo
     * de 200.
     */
    private static int computeCandidateLimit(int limit) {
        return Math.min(MAX_FILTER_CANDIDATES, Math.max(limit * 4, 100));
    }

    private static String usernameOf(TourAuthor author) {
        return author == null ? null : author.username();
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite de resultados debe estar entre 1 y 100.");
        }
    }
}
