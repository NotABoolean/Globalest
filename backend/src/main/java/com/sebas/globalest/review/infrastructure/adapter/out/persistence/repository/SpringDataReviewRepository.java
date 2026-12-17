package com.sebas.globalest.review.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.review.infrastructure.adapter.out.persistence.entity.ReviewJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SpringDataReviewRepository extends JpaRepository<ReviewJpaEntity, UUID> {

    List<ReviewJpaEntity> findByTourIdOrderByCreatedAtDesc(UUID tourId, Limit limit);

    long countByTourId(UUID tourId);

    @Query("select coalesce(avg(r.rating), 0) from ReviewJpaEntity r where r.tourId = :tourId")
    double averageRatingByTourId(@Param("tourId") UUID tourId);
}
