package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourStopJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla de paradas.
 *
 * <p>Para qué sirve: da las paradas de varios tours de una sola vez, ya ordenadas.
 *
 * <p>Por dentro: Spring lee el nombre del método y crea la consulta.
 */
public interface SpringDataTourStopRepository extends JpaRepository<TourStopJpaEntity, UUID> {
    List<TourStopJpaEntity> findByTourIdInOrderByPositionAsc(Collection<UUID> tourIds);
}
