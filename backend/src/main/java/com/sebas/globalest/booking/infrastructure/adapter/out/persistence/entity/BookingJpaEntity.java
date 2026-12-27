package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Cancellation;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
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

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_reason", length = 32)
    private CancellationReason cancelReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_category", length = 16)
    private CancellationCategory cancelCategory;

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
            Instant updatedAt,
            Cancellation cancellation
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
        setCancellation(cancellation);
    }

    /**
     * Única modificación permitida: el estado, por qué se canceló y la fecha del cambio.
     */
    public void updateStatus(BookingStatus status, Cancellation cancellation, Instant updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
        setCancellation(cancellation);
    }

    private void setCancellation(Cancellation cancellation) {
        this.cancelledAt = cancellation == null ? null : cancellation.at();
        this.cancelReason = cancellation == null ? null : cancellation.reason();
        this.cancelCategory = cancellation == null ? null : cancellation.category();
    }

    public Cancellation getCancellation() {
        return cancelledAt == null ? null : new Cancellation(cancelledAt, cancelReason, cancelCategory);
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
