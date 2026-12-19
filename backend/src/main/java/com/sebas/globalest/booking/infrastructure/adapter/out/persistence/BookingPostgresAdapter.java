package com.sebas.globalest.booking.infrastructure.adapter.out.persistence;

import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.mapper.BookingPersistenceMapper;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.repository.SpringDataBookingRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: la pieza que guarda y busca reservas en PostgreSQL.
 *
 * <p>Para qué sirve: cumple lo que pide BookingRepository, de modo que el dominio no sabe nada de la
 * base de datos.
 *
 * <p>Por dentro: incluye el bloqueo que impide vender de más y traduce el error de clave repetida.
 */
@Repository
public class BookingPostgresAdapter implements BookingRepository {

    private static final String UK_BOOKINGS_USER_IDEMPOTENCY = "uk_bookings_user_idempotency";
    // FOR UPDATE es la llave: otra transacción que quiera bloquear la misma fila tiene que esperar.
    private static final String LOCK_TOUR_FOR_BOOKING_SQL =
            "SELECT id, author_id, capacity, price FROM tours WHERE id = :tourId FOR UPDATE";

    private final SpringDataBookingRepository springDataBookingRepository;
    private final EntityManager entityManager;

    public BookingPostgresAdapter(
            SpringDataBookingRepository springDataBookingRepository,
            EntityManager entityManager
    ) {
        this.springDataBookingRepository = springDataBookingRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<TourBookingTarget> lockTourForBooking(UUID tourId) {
        Objects.requireNonNull(tourId, "El identificador del tour no puede ser nulo.");

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(LOCK_TOUR_FOR_BOOKING_SQL)
                .setParameter("tourId", tourId)
                .getResultList();

        if (rows.isEmpty()) {
            return Optional.empty();
        }

        Object[] row = rows.getFirst();
        return Optional.of(new TourBookingTarget(
                (UUID) row[0],
                (UUID) row[1],
                ((Number) row[2]).intValue(),
                (BigDecimal) row[3]
        ));
    }

    @Override
    public int countConfirmedSeatsByTourId(UUID tourId) {
        Objects.requireNonNull(tourId, "El identificador del tour no puede ser nulo.");
        return springDataBookingRepository.sumSeatsByTourIdAndStatus(tourId, BookingStatus.CONFIRMED);
    }

    /**
     * Si la reserva ya existe solo actualiza su estado, que es lo único que puede cambiar. Si no, la
     * crea.
     */
    @Override
    public Booking save(Booking booking) {
        Objects.requireNonNull(booking, "La reserva no puede ser nula.");

        Optional<BookingJpaEntity> existingOpt = springDataBookingRepository.findById(booking.getId());
        if (existingOpt.isPresent()) {
            BookingJpaEntity existing = existingOpt.get();
            existing.updateStatus(booking.getStatus(), booking.getUpdatedAt());
            return BookingPersistenceMapper.toDomain(springDataBookingRepository.saveAndFlush(existing));
        }

        try {
            BookingJpaEntity saved = springDataBookingRepository.saveAndFlush(
                    BookingPersistenceMapper.toEntity(booking)
            );
            return BookingPersistenceMapper.toDomain(saved);
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex);
        }
    }

    @Override
    public Optional<Booking> findById(UUID bookingId) {
        Objects.requireNonNull(bookingId, "El identificador de la reserva no puede ser nulo.");
        return springDataBookingRepository.findById(bookingId).map(BookingPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Booking> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey) {
        Objects.requireNonNull(userId, "El identificador del usuario no puede ser nulo.");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return springDataBookingRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey.strip())
                .map(BookingPersistenceMapper::toDomain);
    }

    @Override
    public List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId, int limit) {
        Objects.requireNonNull(userId, "El identificador del usuario no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }
        return springDataBookingRepository.findByUserIdOrderByCreatedAtDesc(userId, Limit.of(limit)).stream()
                .map(BookingPersistenceMapper::toDomain)
                .toList();
    }

    /**
     * Si PostgreSQL rechaza la reserva por clave de idempotencia repetida, lo convierte en una
     * excepción con significado. Cualquier otro error se devuelve tal cual.
     */
    private RuntimeException translateConstraintViolation(DataIntegrityViolationException ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof ConstraintViolationException cve && cve.getConstraintName() != null) {
                if (cve.getConstraintName().toLowerCase(Locale.ROOT).contains(UK_BOOKINGS_USER_IDEMPOTENCY)) {
                    return new IdempotencyConflictException(
                            "Ya existe una reserva procesada con esta clave de idempotencia."
                    );
                }
            }
            current = current.getCause();
        }

        Throwable rootCause = ex.getMostSpecificCause();
        String message = rootCause.getMessage();
        if (message != null && message.toLowerCase(Locale.ROOT).contains(UK_BOOKINGS_USER_IDEMPOTENCY)) {
            return new IdempotencyConflictException(
                    "Ya existe una reserva procesada con esta clave de idempotencia."
            );
        }

        return ex;
    }
}
