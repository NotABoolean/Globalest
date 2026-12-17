package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SpringDataTourRepository extends JpaRepository<TourJpaEntity, UUID> {

    // findWithinBoundingBox, se nutre de consulta nativa PostGIS sobre tours para enviar (List<TourJpaEntity>) a -> TourPostgresAdapter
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
