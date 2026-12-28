package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla bookings.
 *
 * <p>Para qué sirve: Spring crea las sencillas a partir del nombre del método.
 *
 * <p>Por dentro: coalesce(sum(...), 0) devuelve 0 cuando aún no hay reservas; sin él devolvería null.
 */
public interface SpringDataBookingRepository extends JpaRepository<BookingJpaEntity, UUID> {

    @Query("select coalesce(sum(b.seats), 0) from BookingJpaEntity b where b.occurrenceId = :occurrenceId and b.status = :status")
    int sumSeatsByOccurrenceIdAndStatus(@Param("occurrenceId") UUID occurrenceId, @Param("status") BookingStatus status);

    Optional<BookingJpaEntity> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    List<BookingJpaEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Limit limit);

    /**
     * Bloquea las reservas que devuelve. Si un viajero está cancelando la suya, se espera a que termine en vez de
     * fallar. Van por orden de id para que dos operaciones a la vez no se esperen la una a la otra.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<BookingJpaEntity> findByOccurrenceIdInAndStatusOrderById(Collection<UUID> occurrenceIds, BookingStatus status);
}
