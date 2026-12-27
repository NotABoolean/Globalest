package com.sebas.globalest.tour.infrastructure.adapter.out.persistence;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.persistence.ConstraintViolationTranslator;
import com.sebas.globalest.tour.domain.exception.DuplicateOccurrenceException;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourPin;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourStop;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourOccurrenceJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourStopJpaEntity;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper.TourPersistenceMapper;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourOccurrenceRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourRepository;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository.SpringDataTourStopRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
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
 * <p>Por dentro: un tour está repartido en varias tablas (tours, categorías, imágenes y paradas).
 * Al guardar se escribe en todas y al leer se vuelve a juntar.
 */
@Repository
public class TourPostgresAdapter implements TourRepository {

    private static final String UK_OCCURRENCES_TOUR_DATE_START = "uk_tour_occurrences_tour_date_start";

    /**
     * Busca tours a menos de X metros. "geography" hace que PostGIS mida metros reales sobre la
     * Tierra, no grados. ST_DWithin puede usar el índice y por eso es rápido; ST_Distance solo calcula
     * la cifra que se enseña. Los promocionados salen primero.
     *
     * <p>Va en tres pasos: "nearby" reúne los lugares de encuentro y las paradas que están cerca;
     * "closest" deja una sola fila por tour, la de su punto más cercano (sin esto, un tour con tres
     * paradas cerca saldría tres veces); y al final se añaden los datos del tour.
     */
    private static final String FIND_WITHIN_RADIUS_SQL = """
            WITH nearby AS (
                SELECT m.id AS tour_id,
                       ST_Distance(
                           CAST(m.location AS geography),
                           CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography)
                       ) AS meters
                FROM tours m
                WHERE ST_DWithin(
                    CAST(m.location AS geography),
                    CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography),
                    :radiusMeters
                )
                UNION ALL
                SELECT s.tour_id,
                       ST_Distance(
                           CAST(s.location AS geography),
                           CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography)
                       ) AS meters
                FROM tour_stops s
                WHERE ST_DWithin(
                    CAST(s.location AS geography),
                    CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography),
                    :radiusMeters
                )
            ),
            closest AS (
                SELECT tour_id, MIN(meters) AS distance_meters
                FROM nearby
                GROUP BY tour_id
            )
            SELECT t.id, t.version, t.author_id, t.author_role, t.name, t.description,
                   t.price, t.duration_seconds, t.location, t.capacity, t.promoted,
                   t.created_at, t.updated_at,
                   c.distance_meters
            FROM closest c
            JOIN tours t ON t.id = c.tour_id
            WHERE t.deleted_at IS NULL
            ORDER BY t.promoted DESC, c.distance_meters ASC, t.id ASC
            LIMIT :limit
            """;

    /**
     * Los pines del mapa en una sola consulta: solo las columnas que se dibujan, la primera foto y las
     * categorías pegadas en un texto. Las separa chr(31), un carácter que ninguna categoría puede tener.
     * COUNT(*) OVER () cuenta todos los tours de la zona, también los que LIMIT deja fuera.
     */
    private static final String FIND_PINS_SQL = """
            SELECT t.id, t.name, t.price, t.duration_seconds,
                   ST_Y(t.location) AS latitude, ST_X(t.location) AS longitude,
                   t.capacity, t.promoted,
                   (SELECT i.url FROM tour_images i
                    WHERE i.tour_id = t.id ORDER BY i.position LIMIT 1) AS cover_url,
                   (SELECT string_agg(c.slug, chr(31) ORDER BY c.slug)
                    FROM tour_categories tc JOIN categories c ON c.id = tc.category_id
                    WHERE tc.tour_id = t.id) AS categories,
                   COUNT(*) OVER () AS total
            FROM tours t
            WHERE t.location && ST_MakeEnvelope(:minLon, :minLat, :maxLon, :maxLat, 4326)
              AND ST_Intersects(t.location, ST_MakeEnvelope(:minLon, :minLat, :maxLon, :maxLat, 4326))
              AND t.deleted_at IS NULL
            ORDER BY t.promoted DESC, t.created_at DESC, t.id DESC
            LIMIT :limit
            """;

    private final SpringDataTourRepository springDataTourRepository;
    private final SpringDataTourOccurrenceRepository occurrenceRepository;
    private final SpringDataTourStopRepository stopRepository;
    private final EntityManager entityManager;

    public TourPostgresAdapter(
            SpringDataTourRepository springDataTourRepository,
            SpringDataTourOccurrenceRepository occurrenceRepository,
            SpringDataTourStopRepository stopRepository,
            EntityManager entityManager
    ) {
        this.springDataTourRepository = springDataTourRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.stopRepository = stopRepository;
        this.entityManager = entityManager;
    }

    /**
     * Guarda el tour y después sus categorías, imágenes y paradas. Todo va en la transacción que abre el
     * servicio: o se guarda entero o no se guarda nada.
     */
    @Override
    public Tour save(Tour tour) {
        Objects.requireNonNull(tour, "El tour no puede ser nulo.");
        TourJpaEntity saved = springDataTourRepository.saveAndFlush(TourPersistenceMapper.toEntity(tour));
        saveCategories(saved.getId(), tour.getCategories());
        saveImages(saved.getId(), tour.getImageUrls());
        saveStops(saved.getId(), tour.getStops());
        return hydrateEntity(saved, tour.getCategories(), tour.getImageUrls(), tour.getStops());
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
    public TourPins findPinsWithinBoundingBox(GeoBoundingBox box, int limit) {
        Objects.requireNonNull(box, "El bounding box no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(FIND_PINS_SQL)
                .setParameter("minLat", box.minLat().doubleValue())
                .setParameter("minLon", box.minLon().doubleValue())
                .setParameter("maxLat", box.maxLat().doubleValue())
                .setParameter("maxLon", box.maxLon().doubleValue())
                .setParameter("limit", limit)
                .getResultList();
        long total = rows.isEmpty() ? 0 : ((Number) rows.getFirst()[10]).longValue();
        return new TourPins(rows.stream().map(TourPostgresAdapter::toPin).toList(), total);
    }

    private static TourPin toPin(Object[] row) {
        String categories = (String) row[9];
        return new TourPin(
                (UUID) row[0],
                (String) row[1],
                (BigDecimal) row[2],
                Duration.ofSeconds(((Number) row[3]).longValue()),
                new GeoLocation(
                        BigDecimal.valueOf(((Number) row[4]).doubleValue()),
                        BigDecimal.valueOf(((Number) row[5]).doubleValue())
                ),
                ((Number) row[6]).intValue(),
                (Boolean) row[7],
                categories == null ? List.of() : List.of(categories.split("\u001F")),
                (String) row[8]
        );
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
                        WHERE t.deleted_at IS NULL
                        ORDER BY t.promoted DESC, t.created_at DESC, t.id DESC
                        LIMIT :limit
                        """, TourJpaEntity.class)
                .setParameter("limit", limit)
                .getResultList();
        return hydrateTours(entities);
    }

    @Override
    public Map<UUID, TourAuthor> findAuthorsByIds(Collection<UUID> authorIds) {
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
                        SELECT id, username, photo
                        FROM users
                        WHERE id IN (:ids)
                        """)
                .setParameter("ids", distinctIds)
                .getResultList();
        Map<UUID, TourAuthor> result = new HashMap<>(rows.size());
        for (Object[] row : rows) {
            result.put((UUID) row[0], new TourAuthor((String) row[1], (String) row[2]));
        }
        return Map.copyOf(result);
    }

    @Override
    public boolean existsById(UUID id) {
        Objects.requireNonNull(id, "El id del tour no puede ser nulo.");
        return springDataTourRepository.existsById(id);
    }

    @Override
    @Transactional
    public TourOccurrence saveOccurrence(TourOccurrence occurrence) {
        Objects.requireNonNull(occurrence, "El horario del tour no puede ser nulo.");
        try {
            return occurrenceRepository.saveAndFlush(TourOccurrenceJpaEntity.fromDomain(occurrence)).toDomain();
        } catch (DataIntegrityViolationException ex) {
            // Lo decide PostgreSQL y no una consulta previa: con dos clics a la vez, las dos verían el hueco libre.
            throw ConstraintViolationTranslator.translate(
                    ex, Map.of(UK_OCCURRENCES_TOUR_DATE_START, DuplicateOccurrenceException::new)
            );
        }
    }

    @Override
    public List<TourOccurrence> findOccurrencesByTourId(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return occurrenceRepository.findByTourIdAndCancelledAtIsNullOrderByDateAscStartTimeAsc(tourId).stream()
                .map(TourOccurrenceJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<TourOccurrence> lockOccurrence(UUID tourId, UUID occurrenceId) {
        return occurrenceRepository.findByIdAndTourIdAndCancelledAtIsNull(occurrenceId, tourId)
                .map(TourOccurrenceJpaEntity::toDomain);
    }

    @Override
    public void lockOccurrences(UUID tourId) {
        entityManager.createNativeQuery("SELECT id FROM tour_occurrences WHERE tour_id = :tourId ORDER BY id FOR UPDATE")
                .setParameter("tourId", tourId)
                .getResultList();
    }

    @Override
    @Transactional
    public void cancelOccurrences(
            Collection<UUID> occurrenceIds,
            CancellationReason reason,
            ForceMajeure forceMajeure,
            Instant now
    ) {
        List<TourOccurrenceJpaEntity> departures = occurrenceRepository.findAllById(occurrenceIds);
        departures.forEach(departure -> departure.cancel(reason, forceMajeure, now));
        occurrenceRepository.saveAllAndFlush(departures);
    }

    @Override
    public Map<UUID, Integer> countReservedSeatsByOccurrence(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT occurrence_id, SUM(seats)
                        FROM bookings
                        WHERE tour_id = :tourId AND status = 'CONFIRMED'
                        GROUP BY occurrence_id
                        """)
                .setParameter("tourId", tourId)
                .getResultList();
        Map<UUID, Integer> result = new HashMap<>(rows.size());
        for (Object[] row : rows) {
            result.put((UUID) row[0], ((Number) row[1]).intValue());
        }
        return result;
    }

    @Override
    public void markDeleted(UUID tourId, Instant now) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        int updated = entityManager.createNativeQuery("""
                        UPDATE tours
                        SET deleted_at = :now, updated_at = :now, version = version + 1
                        WHERE id = :tourId AND deleted_at IS NULL
                        """)
                .setParameter("now", now)
                .setParameter("tourId", tourId)
                .executeUpdate();
        if (updated == 0) {
            throw new TourNotFoundException(tourId);
        }
    }

    @Override
    @Transactional
    public List<String> purgeDeletedByAuthor(UUID authorId) {
        Objects.requireNonNull(authorId, "El id del autor no puede ser nulo.");
        @SuppressWarnings("unchecked")
        List<String> photos = entityManager.createNativeQuery("""
                        SELECT DISTINCT substring(i.url FROM '/api/v1/media/tours/([0-9a-f-]{36}[.][a-z]{3})$')
                        FROM tour_images i
                        JOIN tours t ON t.id = i.tour_id
                        WHERE t.author_id = :authorId AND t.deleted_at IS NOT NULL
                          AND i.url ~ '/api/v1/media/tours/[0-9a-f-]{36}[.][a-z]{3}$'
                        """)
                .setParameter("authorId", authorId)
                .getResultList();

        for (String sql : List.of(
                "DELETE FROM tour_images WHERE tour_id IN (SELECT id FROM tours WHERE author_id = :authorId AND deleted_at IS NOT NULL)",
                "DELETE FROM tour_stops WHERE tour_id IN (SELECT id FROM tours WHERE author_id = :authorId AND deleted_at IS NOT NULL)",
                "UPDATE tours SET description = '' WHERE author_id = :authorId AND deleted_at IS NOT NULL",
                // Las notas de causa mayor las escribió quien se va y pueden contener datos de salud.
                "UPDATE tour_occurrences SET cancel_note = NULL WHERE tour_id IN (SELECT id FROM tours WHERE author_id = :authorId AND deleted_at IS NOT NULL)",
                """
                DELETE FROM tours t
                WHERE t.author_id = :authorId AND t.deleted_at IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.tour_id = t.id)
                """
        )) {
            entityManager.createNativeQuery(sql).setParameter("authorId", authorId).executeUpdate();
        }
        if (photos.isEmpty()) {
            return List.of();
        }

        // Un tour puede enlazar la foto que subió otra persona. Si alguien la sigue usando, no se borra.
        @SuppressWarnings("unchecked")
        List<String> stillUsed = entityManager.createNativeQuery("""
                        SELECT substring(url FROM '/api/v1/media/tours/([0-9a-f-]{36}[.][a-z]{3})$')
                        FROM tour_images
                        WHERE substring(url FROM '/api/v1/media/tours/([0-9a-f-]{36}[.][a-z]{3})$') IN (:photos)
                        UNION
                        SELECT photo FROM users WHERE photo IN (:photos)
                        """)
                .setParameter("photos", photos)
                .getResultList();
        return photos.stream().filter(photo -> !stillUsed.contains(photo)).toList();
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
     * Borra las paradas del tour y las vuelve a poner, numeradas desde 1 según su lugar en la lista.
     */
    private void saveStops(UUID tourId, List<TourStop> stops) {
        entityManager.createNativeQuery("DELETE FROM tour_stops WHERE tour_id = :tourId")
                .setParameter("tourId", tourId)
                .executeUpdate();
        for (int i = 0; i < stops.size(); i++) {
            entityManager.persist(TourStopJpaEntity.fromDomain(tourId, i + 1, stops.get(i)));
        }
        entityManager.flush();
    }

    /**
     * Completa varios tours a la vez con solo tres consultas: categorías, imágenes y paradas. Hacerlo
     * tour a tour sería el problema "N+1": cien tours, trescientas consultas.
     */
    private List<Tour> hydrateTours(List<TourJpaEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }

        List<UUID> tourIds = entities.stream().map(TourJpaEntity::getId).toList();
        Map<UUID, List<String>> categoriesByTour = loadCategoriesByTourIds(tourIds);
        Map<UUID, List<String>> imagesByTour = loadImagesByTourIds(tourIds);
        Map<UUID, List<TourStop>> stopsByTour = loadStopsByTourIds(tourIds);

        return entities.stream()
                .map(entity -> hydrateEntity(
                        entity,
                        categoriesByTour.getOrDefault(entity.getId(), List.of()),
                        imagesByTour.getOrDefault(entity.getId(), List.of()),
                        stopsByTour.getOrDefault(entity.getId(), List.of())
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

    private Map<UUID, List<TourStop>> loadStopsByTourIds(List<UUID> tourIds) {
        Map<UUID, List<TourStop>> result = new HashMap<>();
        for (TourStopJpaEntity stop : stopRepository.findByTourIdInOrderByPositionAsc(tourIds)) {
            result.computeIfAbsent(stop.getTourId(), _ -> new ArrayList<>()).add(stop.toDomain());
        }
        return result;
    }

    /**
     * Monta un Tour completo a partir de la fila, sus categorías, sus imágenes y sus paradas.
     */
    private Tour hydrateEntity(
            TourJpaEntity entity,
            List<String> categories,
            List<String> imageUrls,
            List<TourStop> stops
    ) {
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
                stops,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
