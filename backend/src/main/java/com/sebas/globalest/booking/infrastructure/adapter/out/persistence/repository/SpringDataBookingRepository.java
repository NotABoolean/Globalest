package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataBookingRepository extends JpaRepository<BookingJpaEntity, UUID> {

    @Query("select coalesce(sum(b.seats), 0) from BookingJpaEntity b where b.tourId = :tourId and b.status = :status")
    int sumSeatsByTourIdAndStatus(@Param("tourId") UUID tourId, @Param("status") BookingStatus status);

    Optional<BookingJpaEntity> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    List<BookingJpaEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Limit limit);
}
