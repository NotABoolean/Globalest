package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourOccurrenceJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla de horarios.
 *
 * <p>Para qué sirve: da los horarios de un tour que siguen en pie, ordenados por fecha y hora.
 *
 * <p>Por dentro: Spring lee el nombre del método y crea la consulta.
 */
public interface SpringDataTourOccurrenceRepository extends JpaRepository<TourOccurrenceJpaEntity, UUID> {
    List<TourOccurrenceJpaEntity> findByTourIdAndCancelledAtIsNullOrderByDateAscStartTimeAsc(UUID tourId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TourOccurrenceJpaEntity> findByIdAndTourIdAndCancelledAtIsNull(UUID id, UUID tourId);
}
