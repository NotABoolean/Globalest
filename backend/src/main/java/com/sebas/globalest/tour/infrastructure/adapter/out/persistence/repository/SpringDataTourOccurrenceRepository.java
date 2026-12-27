package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourOccurrenceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla de horarios.
 *
 * <p>Para qué sirve: da los horarios de un tour, ordenados por fecha y hora.
 *
 * <p>Por dentro: Spring lee el nombre del método y crea la consulta.
 */
public interface SpringDataTourOccurrenceRepository extends JpaRepository<TourOccurrenceJpaEntity, UUID> {
    List<TourOccurrenceJpaEntity> findByTourIdOrderByDateAscStartTimeAsc(UUID tourId);
}
