package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity.TourOccurrenceJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SpringDataTourOccurrenceRepository extends JpaRepository<TourOccurrenceJpaEntity, UUID> {
    List<TourOccurrenceJpaEntity> findByTourIdOrderByDateAscStartTimeAsc(UUID tourId);
}
