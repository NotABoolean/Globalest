package com.sebas.globalest.booking.domain.model;

import com.sebas.globalest.booking.domain.exception.BookingCancellationNotAllowedException;
import com.sebas.globalest.booking.domain.exception.DepartureAlreadyStartedException;
import com.sebas.globalest.booking.domain.exception.InsufficientCapacityException;
import com.sebas.globalest.booking.domain.exception.SelfBookingNotAllowedException;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: una reserva de plazas en una salida de un tour.
 *
 * <p>Para qué sirve: reúne las reglas: cuántas plazas se pueden pedir, cuánto cuesta y quién puede
 * cancelar.
 *
 * <p>Por dentro: es Java puro. Casi todo es "final" porque una reserva no se edita: solo puede cambiar
 * su estado al cancelarla.
 */
public class Booking {

    public static final int MAX_IDEMPOTENCY_KEY_LENGTH = 128;
    /** Antelación mínima para cancelar: deja al autor un día para volver a vender la plaza. */
    public static final Duration CANCELLATION_NOTICE = Duration.ofHours(24);

    private final UUID id;
    private final UUID tourId;
    // Es null solo en las reservas canceladas de cuando aún no se elegía fecha.
    private final Departure departure;
    private final UUID userId;
    private final int seats;
    private final BigDecimal totalPrice;
    private BookingStatus status;
    private final String idempotencyKey;
    private final Instant createdAt;
    private Instant updatedAt;
    // Es null si está activa o si se canceló antes de que se guardara el motivo.
    private Cancellation cancellation;

    public Booking(
            UUID id,
            UUID tourId,
            Departure departure,
            UUID userId,
            int seats,
            BigDecimal totalPrice,
            BookingStatus status,
            String idempotencyKey,
            Instant createdAt,
            Instant updatedAt,
            Cancellation cancellation
    ) {
        if (id == null || tourId == null || userId == null || totalPrice == null
                || status == null || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("Los campos obligatorios de la reserva no pueden ser nulos.");
        }
        if (departure == null && status != BookingStatus.CANCELLED) {
            throw new IllegalArgumentException("Una reserva activa tiene que ser de una salida concreta.");
        }
        if (seats <= 0) {
            throw new IllegalArgumentException("El número de plazas debe ser mayor que cero.");
        }
        if (totalPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio total no puede ser negativo.");
        }

        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);

        this.id = id;
        this.tourId = tourId;
        this.departure = departure;
        this.userId = userId;
        this.seats = seats;
        this.totalPrice = totalPrice;
        this.status = status;
        this.idempotencyKey = normalizedKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.cancellation = cancellation;
    }

    public static Booking create(
            TourBookingTarget target,
            UUID userId,
            int seats,
            int alreadyReservedSeats,
            Instant now
    ) {
        // Versión corta, para reservas sin clave de idempotencia.
        return create(target, userId, seats, alreadyReservedSeats, null, now);
    }

    public static Booking create(
            TourBookingTarget target,
            UUID userId,
            int seats,
            int alreadyReservedSeats,
            String idempotencyKey,
            Instant now
    ) {
        if (target == null || userId == null || now == null) {
            throw new IllegalArgumentException("Los datos obligatorios para crear la reserva no pueden ser nulos.");
        }
        if (seats <= 0) {
            throw new IllegalArgumentException("El número de plazas debe ser mayor que cero.");
        }
        if (alreadyReservedSeats < 0) {
            throw new IllegalArgumentException("Las plazas ya reservadas no pueden ser negativas.");
        }
        if (target.authorId().equals(userId)) {
            throw new SelfBookingNotAllowedException();
        }
        if (!target.departure().startsAt().isAfter(now)) {
            throw new DepartureAlreadyStartedException();
        }

        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);

        // Este cálculo solo es fiable porque el servicio bloqueó antes la salida.
        int available = target.capacity() - alreadyReservedSeats;
        if (seats > available) {
            throw new InsufficientCapacityException(target.tourId(), Math.max(0, available), seats);
        }

        // El precio se calcula aquí y se guarda. Así, si el tour sube de precio, esta reserva no
        // cambia.
        BigDecimal totalPrice = target.unitPrice().multiply(BigDecimal.valueOf(seats));
        return new Booking(
                UuidV7.generate(),
                target.tourId(),
                target.departure(),
                userId,
                seats,
                totalPrice,
                BookingStatus.CONFIRMED,
                normalizedKey,
                now,
                now,
                null
        );
    }

    /**
     * Limpia la clave. Si viene vacía se trata como si no hubiera.
     */
    private static String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        String stripped = idempotencyKey.strip();
        if (stripped.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new IllegalArgumentException("La clave de idempotencia no puede superar los 128 caracteres.");
        }
        return stripped;
    }

    /**
     * Cancela la reserva. Solo puede hacerlo su titular, una sola vez y hasta 24 horas antes de la
     * salida.
     */
    public void cancel(UUID requesterId, Instant now) {
        if (requesterId == null || now == null) {
            throw new IllegalArgumentException("El solicitante y la fecha de cancelación son obligatorios.");
        }
        if (!userId.equals(requesterId)) {
            throw new BookingCancellationNotAllowedException("Solo el titular puede cancelar su reserva.");
        }
        if (status == BookingStatus.CANCELLED) {
            throw new BookingCancellationNotAllowedException("La reserva ya se encuentra cancelada.");
        }
        if (now.isAfter(cancellableUntil())) {
            throw new BookingCancellationNotAllowedException(
                    "Solo se puede cancelar hasta 24 horas antes de la salida."
            );
        }
        markCancelled(CancellationReason.TRAVELER_CANCELLED, null, now);
    }

    /**
     * Cancela la reserva porque el autor ha cancelado la salida o el tour. No hay plazo de 24 horas: ese plazo
     * protege al autor. El suyo, de 7 días, lo comprueba antes AuthorCancellationPolicy.
     */
    public void cancelByAuthor(CancellationReason reason, CancellationCategory category, Instant now) {
        if (status == BookingStatus.CANCELLED) {
            throw new BookingCancellationNotAllowedException("La reserva ya se encuentra cancelada.");
        }
        markCancelled(reason, category, now);
    }

    private void markCancelled(CancellationReason reason, CancellationCategory category, Instant now) {
        this.cancellation = new Cancellation(now, reason, category);
        this.status = BookingStatus.CANCELLED;
        this.updatedAt = now;
    }

    /**
     * Último momento en que se puede cancelar, o null si la reserva no tiene salida.
     */
    public Instant cancellableUntil() {
        return departure == null ? null : departure.startsAt().minus(CANCELLATION_NOTICE);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTourId() {
        return tourId;
    }

    public Departure getDeparture() {
        return departure;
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

    public Cancellation getCancellation() {
        return cancellation;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Booking booking)) return false;
        return Objects.equals(id, booking.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
