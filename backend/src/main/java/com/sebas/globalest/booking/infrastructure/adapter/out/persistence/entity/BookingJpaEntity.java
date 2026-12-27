package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.booking.domain.model.BookingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla bookings.
 *
 * <p>Para qué sirve: le dice a Hibernate qué campo de Java va en qué columna.
 *
 * <p>Por dentro: las columnas con updatable = false no se pueden modificar después de crear la
 * reserva.
 */
@Entity
@Table(name = "bookings")
public class BookingJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    @Column(nullable = false)
    // Número que sube en cada cambio. Si dos personas editan la misma fila a la vez, el segundo
    // guardado falla en lugar de borrar lo que hizo el primero.
    private Long version;

    @Column(name = "tour_id", nullable = false, updatable = false)
    private UUID tourId;

    @Column(name = "occurrence_id", updatable = false)
    private UUID occurrenceId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false)
    private int seats;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookingStatus status;

    @Column(name = "idempotency_key", length = 128, updatable = false)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BookingJpaEntity() {
    }

    public BookingJpaEntity(
            UUID id,
            UUID tourId,
            UUID occurrenceId,
            UUID userId,
            int seats,
            BigDecimal totalPrice,
            BookingStatus status,
            String idempotencyKey,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.tourId = tourId;
        this.occurrenceId = occurrenceId;
        this.userId = userId;
        this.seats = seats;
        this.totalPrice = totalPrice;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * Única modificación permitida: el estado y la fecha del cambio.
     */
    public void updateStatus(BookingStatus status, Instant updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }

    public UUID getTourId() {
        return tourId;
    }

    public UUID getOccurrenceId() {
        return occurrenceId;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getSeats() {
        return seats;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BookingJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
