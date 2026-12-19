package com.sebas.globalest.tour.infrastructure.adapter.out.persistence;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourOccurrenceJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper.TourPersistenceMapper;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourOccurrenceRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: la pieza que guarda y busca tours en PostgreSQL.
 *
 * <p>Para qué sirve: cumple lo que pide TourRepository, de modo que el dominio no sabe nada de la base
 * de datos.
 *
 * <p>Por dentro: un tour está repartido en varias tablas (tours, categorías e imágenes). Al guardar se
 * escribe en todas y al leer se vuelve a juntar.
 */
@Repository
public class TourPostgresAdapter implements TourRepository {

    /**
     * Busca tours a menos de X metros. "geography" hace que PostGIS mida metros reales sobre la
     * Tierra, no grados. ST_DWithin puede usar el índice y por eso es rápido; ST_Distance solo calcula
     * la cifra que se enseña. Los promocionados salen primero.
     */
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
    private final SpringDataTourOccurrenceRepository occurrenceRepository;
    private final EntityManager entityManager;

    public TourPostgresAdapter(
            SpringDataTourRepository springDataTourRepository,
            SpringDataTourOccurrenceRepository occurrenceRepository,
            EntityManager entityManager
    ) {
        this.springDataTourRepository = springDataTourRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.entityManager = entityManager;
    }

    /**
     * Guarda el tour y después sus categorías e imágenes. Todo va en la transacción que abre el
     * servicio: o se guarda entero o no se guarda nada.
     */
    @Override
    public Tour save(Tour tour) {
        Objects.requireNonNull(tour, "El tour no puede ser nulo.");
        TourJpaEntity saved = springDataTourRepository.saveAndFlush(TourPersistenceMapper.toEntity(tour));
        saveCategories(saved.getId(), tour.getCategories());
        saveImages(saved.getId(), tour.getImageUrls());
        return hydrateEntity(saved, tour.getCategories(), tour.getImageUrls());
    }

    @Override
    public Optional<Tour> findById(UUID id) {
        Objects.requireNonNull(id, "El id del tour no puede ser nulo.");
        return springDataTourRepository.findById(id)
                .map(entity -> hydrateTours(List.of(entity)).getFirst());
    }

    @Override
    public List<Tour> findAllByIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return hydrateTours(springDataTourRepository.findAllById(ids));
    }

    @Override
    public List<Tour> findByAuthorId(UUID authorId, int limit) {
        Objects.requireNonNull(authorId, "El id del autor no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }
        return hydrateTours(springDataTourRepository.findByAuthorIdOrderByCreatedAtDesc(authorId, Limit.of(limit)));
    }

    /**
     * Cada fila trae dos cosas: el tour y su distancia. Después se completan los tours con sus
     * categorías e imágenes.
     */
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

        if (rows.isEmpty()) {
            return List.of();
        }

        List<TourJpaEntity> entities = rows.stream()
                .map(row -> (TourJpaEntity) row[0])
                .toList();
        List<Tour> hydrated = hydrateTours(entities);

        List<TourWithDistance> results = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            double distance = ((Number) rows.get(i)[1]).doubleValue();
            results.add(new TourWithDistance(hydrated.get(i), distance));
        }
        return results;
    }

    @Override
    public List<Tour> findWithinBoundingBox(GeoBoundingBox box, int limit) {
        Objects.requireNonNull(box, "El bounding box no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }

        List<TourJpaEntity> entities = springDataTourRepository.findWithinBoundingBox(
                box.minLat().doubleValue(),
                box.minLon().doubleValue(),
                box.maxLat().doubleValue(),
                box.maxLon().doubleValue(),
                limit
        );
        return hydrateTours(entities);
    }

    @Override
    public List<Tour> findRecentForSearch(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }
        @SuppressWarnings("unchecked")
        List<TourJpaEntity> entities = entityManager.createNativeQuery("""
                        SELECT t.*
                        FROM tours t
                        ORDER BY t.promoted DESC, t.created_at DESC, t.id DESC
                        LIMIT :limit
                        """, TourJpaEntity.class)
                .setParameter("limit", limit)
                .getResultList();
        return hydrateTours(entities);
    }

    @Override
    public Map<UUID, String> findAuthorUsernamesByIds(Collection<UUID> authorIds) {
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
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT id, username
                        FROM users
                        WHERE id IN (:ids)
                        """)
                .setParameter("ids", distinctIds)
                .getResultList();
        Map<UUID, String> result = new HashMap<>(rows.size());
        for (Object[] row : rows) {
            result.put((UUID) row[0], (String) row[1]);
        }
        return Map.copyOf(result);
    }

    @Override
    public TourOccurrence saveOccurrence(TourOccurrence occurrence) {
        Objects.requireNonNull(occurrence, "El horario del tour no puede ser nulo.");
        TourOccurrenceJpaEntity saved = occurrenceRepository.saveAndFlush(
                TourOccurrenceJpaEntity.fromDomain(occurrence)
        );
        return saved.toDomain();
    }

    @Override
    public List<TourOccurrence> findOccurrencesByTourId(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return occurrenceRepository.findByTourIdOrderByDateAscStartTimeAsc(tourId).stream()
                .map(TourOccurrenceJpaEntity::toDomain)
                .toList();
    }

    /**
     * Borra las categorías del tour y las vuelve a poner. ON CONFLICT DO NOTHING significa "si la
     * categoría ya existe, úsala sin dar error".
     */
    private void saveCategories(UUID tourId, List<String> categories) {
        entityManager.createNativeQuery("DELETE FROM tour_categories WHERE tour_id = :tourId")
                .setParameter("tourId", tourId)
                .executeUpdate();
        for (String slug : categories) {
            entityManager.createNativeQuery("""
                            INSERT INTO categories (id, slug, name)
                            VALUES (:id, :slug, :name)
                            ON CONFLICT (slug) DO NOTHING
                            """)
                    .setParameter("id", UuidV7.generate())
                    .setParameter("slug", slug)
                    .setParameter("name", slug)
                    .executeUpdate();

            entityManager.createNativeQuery("""
                            INSERT INTO tour_categories (tour_id, category_id)
                            SELECT :tourId, id FROM categories WHERE slug = :slug
                            ON CONFLICT DO NOTHING
                            """)
                    .setParameter("tourId", tourId)
                    .setParameter("slug", slug)
                    .executeUpdate();
        }
    }

    /**
     * Borra las imágenes del tour y las vuelve a poner. position conserva el orden elegido.
     */
    private void saveImages(UUID tourId, List<String> imageUrls) {
        entityManager.createNativeQuery("DELETE FROM tour_images WHERE tour_id = :tourId")
                .setParameter("tourId", tourId)
                .executeUpdate();
        for (int i = 0; i < imageUrls.size(); i++) {
            entityManager.createNativeQuery("""
                            INSERT INTO tour_images (id, tour_id, url, position)
                            VALUES (:id, :tourId, :url, :position)
                            """)
                    .setParameter("id", UuidV7.generate())
                    .setParameter("tourId", tourId)
                    .setParameter("url", imageUrls.get(i))
                    .setParameter("position", i)
                    .executeUpdate();
        }
    }

    /**
     * Completa varios tours a la vez con solo dos consultas, una de categorías y otra de imágenes.
     * Hacerlo tour a tour sería el problema "N+1": cien tours, doscientas consultas.
     */
    private List<Tour> hydrateTours(List<TourJpaEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }

        List<UUID> tourIds = entities.stream().map(TourJpaEntity::getId).toList();
        Map<UUID, List<String>> categoriesByTour = loadCategoriesByTourIds(tourIds);
        Map<UUID, List<String>> imagesByTour = loadImagesByTourIds(tourIds);

        return entities.stream()
                .map(entity -> hydrateEntity(
                        entity,
                        categoriesByTour.getOrDefault(entity.getId(), List.of()),
                        imagesByTour.getOrDefault(entity.getId(), List.of())
                ))
                .toList();
    }

    private Map<UUID, List<String>> loadCategoriesByTourIds(List<UUID> tourIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT tc.tour_id, c.slug
                        FROM tour_categories tc
                        JOIN categories c ON c.id = tc.category_id
                        WHERE tc.tour_id IN (:tourIds)
                        ORDER BY c.slug ASC
                        """)
                .setParameter("tourIds", tourIds)
                .getResultList();

        Map<UUID, List<String>> result = new HashMap<>();
        for (Object[] row : rows) {
            UUID tourId = (UUID) row[0];
            String slug = (String) row[1];
            result.computeIfAbsent(tourId, _ -> new ArrayList<>()).add(slug);
        }
        return result;
    }

    private Map<UUID, List<String>> loadImagesByTourIds(List<UUID> tourIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT ti.tour_id, ti.url
                        FROM tour_images ti
                        WHERE ti.tour_id IN (:tourIds)
                        ORDER BY ti.position ASC
                        """)
                .setParameter("tourIds", tourIds)
                .getResultList();

        Map<UUID, List<String>> result = new HashMap<>();
        for (Object[] row : rows) {
            UUID tourId = (UUID) row[0];
            String url = (String) row[1];
            result.computeIfAbsent(tourId, _ -> new ArrayList<>()).add(url);
        }
        return result;
    }

    /**
     * Monta un Tour completo a partir de la fila, sus categorías y sus imágenes.
     */
    private Tour hydrateEntity(TourJpaEntity entity, List<String> categories, List<String> imageUrls) {
        return new Tour(
                entity.getId(),
                entity.getAuthorId(),
                entity.getAuthorRole(),
                entity.getName(),
                entity.getDescription(),
                entity.getPrice(),
                Duration.ofSeconds(entity.getDurationSeconds()),
                TourPersistenceMapper.toDomain(entity.getLocation()),
                entity.getCapacity(),
                entity.isPromoted(),
                categories,
                imageUrls,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
