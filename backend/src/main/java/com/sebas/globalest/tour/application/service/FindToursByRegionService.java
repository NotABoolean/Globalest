package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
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

@Service
@Transactional(readOnly = true)
public class FindToursByRegionService implements FindToursByRegionUseCase {

    public static final int MAX_LIMIT = 100;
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
        Map<UUID, String> usernames = resolveAuthorUsernames(
                candidates.stream().map(item -> item.tour().getAuthorId()).distinct().toList()
        );
        return candidates.stream()
                .filter(item -> effectiveFilter.matches(item.tour(), usernames.get(item.tour().getAuthorId())))
                .limit(limit)
                .toList();
    }

    // findInBoundingBox, se nutre de GeoBoundingBox y TourRepository para enviar (List<Tour>) a -> TourController (vía FindToursByRegionUseCase)
    @Override
    public List<Tour> findInBoundingBox(GeoBoundingBox box, int limit) {
        return findInBoundingBox(box, TourSearchFilter.empty(), limit);
    }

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

    @Override
    public Map<UUID, String> resolveAuthorUsernames(Collection<UUID> authorIds) {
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
        return tourRepository.findAuthorUsernamesByIds(distinctIds);
    }

    private List<Tour> applyFilter(List<Tour> candidates, TourSearchFilter filter, int limit) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> usernames = resolveAuthorUsernames(
                candidates.stream().map(Tour::getAuthorId).distinct().toList()
        );
        return candidates.stream()
                .filter(tour -> filter.matches(tour, usernames.get(tour.getAuthorId())))
                .limit(limit)
                .toList();
    }

    private static int computeCandidateLimit(int limit) {
        return Math.min(MAX_FILTER_CANDIDATES, Math.max(limit * 4, 100));
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite de resultados debe estar entre 1 y 100.");
        }
    }
}
