package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla tours.
 *
 * <p>Para qué sirve: evita escribir SQL para lo sencillo; la búsqueda por recuadro sí lleva SQL propio
 * porque usa PostGIS.
 *
 * <p>Por dentro: en el recuadro, "&&" descarta rápido con el índice y ST_Intersects confirma los que
 * quedan.
 */
public interface SpringDataTourRepository extends JpaRepository<TourJpaEntity, UUID> {

    List<TourJpaEntity> findByAuthorIdOrderByCreatedAtDesc(UUID authorId, Limit limit);

    @Query(value = """
            SELECT t.*
            FROM tours t
            WHERE t.location && ST_MakeEnvelope(:minLon, :minLat, :maxLon, :maxLat, 4326)
              AND ST_Intersects(t.location, ST_MakeEnvelope(:minLon, :minLat, :maxLon, :maxLat, 4326))
            ORDER BY t.promoted DESC, t.created_at DESC, t.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<TourJpaEntity> findWithinBoundingBox(
            @Param("minLat") double minLat,
            @Param("minLon") double minLon,
            @Param("maxLat") double maxLat,
            @Param("maxLon") double maxLon,
            @Param("limit") int limit
    );
}
