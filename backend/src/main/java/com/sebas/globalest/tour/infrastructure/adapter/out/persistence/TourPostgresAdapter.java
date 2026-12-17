package com.sebas.globalest.tour.infrastructure.adapter.out.persistence;

import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper.TourPersistenceMapper;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class TourPostgresAdapter implements TourRepository {

    private static final String FIND_WITHIN_RADIUS_SQL = """
            SELECT t.id, t.version, t.author_id, t.author_role, t.name, t.description,
                   t.price, t.duration_seconds, t.location, t.capacity, t.promoted,
                   t.created_at, t.updated_at,
                   ST_Distance(
                       CAST(t.location AS geography),
                       CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography)
                   ) AS distance_meters
            FROM tours t
            WHERE ST_DWithin(
                CAST(t.location AS geography),
                CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography),
                :radiusMeters
            )
            ORDER BY t.promoted DESC, distance_meters ASC, t.id ASC
            LIMIT :limit
            """;

    private final SpringDataTourRepository springDataTourRepository;
    private final EntityManager entityManager;

    public TourPostgresAdapter(SpringDataTourRepository springDataTourRepository, EntityManager entityManager) {
        this.springDataTourRepository = springDataTourRepository;
        this.entityManager = entityManager;
    }

    // save, se nutre de Tour, TourPersistenceMapper y SpringDataTourRepository para enviar (Tour) a -> CreateTourService (vía TourRepository)
    @Override
    public Tour save(Tour tour) {
        Objects.requireNonNull(tour, "El tour no puede ser nulo.");
        var saved = springDataTourRepository.saveAndFlush(TourPersistenceMapper.toEntity(tour));
        return TourPersistenceMapper.toDomain(saved);
    }

    // findById, se nutre de SpringDataTourRepository y TourPersistenceMapper para enviar (Optional<Tour>) a -> GetTourDetailService (vía TourRepository)
    @Override
    public Optional<Tour> findById(UUID id) {
        Objects.requireNonNull(id, "El id del tour no puede ser nulo.");
        return springDataTourRepository.findById(id).map(TourPersistenceMapper::toDomain);
    }

    // findAllByIds, se nutre de SpringDataTourRepository y TourPersistenceMapper para enviar (List<Tour>) a -> GetTourHistoryService (vía TourRepository)
    @Override
    public List<Tour> findAllByIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return springDataTourRepository.findAllById(ids).stream()
                .map(TourPersistenceMapper::toDomain)
                .toList();
    }

    // findWithinRadius, se nutre de GeoRadiusQuery, EntityManager (PostGIS) y TourPersistenceMapper para enviar (List<TourWithDistance>) a -> FindToursByRegionService (vía TourRepository)
    @Override
    public List<TourWithDistance> findWithinRadius(GeoRadiusQuery query, int limit) {
        Objects.requireNonNull(query, "La consulta por radio no puede ser nula.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(FIND_WITHIN_RADIUS_SQL, "TourWithDistanceMapping")
                .setParameter("lat", query.center().latitude().doubleValue())
                .setParameter("lon", query.center().longitude().doubleValue())
                .setParameter("radiusMeters", query.radiusMeters())
                .setParameter("limit", limit)
                .getResultList();

        return rows.stream()
                .map(row -> new TourWithDistance(
                        TourPersistenceMapper.toDomain((TourJpaEntity) row[0]),
                        ((Number) row[1]).doubleValue()
                ))
                .toList();
    }

    // findWithinBoundingBox, se nutre de GeoBoundingBox, SpringDataTourRepository y TourPersistenceMapper para enviar (List<Tour>) a -> FindToursByRegionService (vía TourRepository)
    @Override
    public List<Tour> findWithinBoundingBox(GeoBoundingBox box, int limit) {
        Objects.requireNonNull(box, "El bounding box no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }

        return springDataTourRepository.findWithinBoundingBox(
                        box.minLat().doubleValue(),
                        box.minLon().doubleValue(),
                        box.maxLat().doubleValue(),
                        box.maxLon().doubleValue(),
                        limit
                ).stream()
                .map(TourPersistenceMapper::toDomain)
                .toList();
    }
}
