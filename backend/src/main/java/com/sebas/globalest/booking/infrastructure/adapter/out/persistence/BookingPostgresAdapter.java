package com.sebas.globalest.booking.infrastructure.adapter.out.persistence;

import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.BookedTour;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Departure;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.mapper.BookingPersistenceMapper;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.repository.SpringDataBookingRepository;
import com.sebas.globalest.shared.infrastructure.persistence.ConstraintViolationTranslator;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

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
    // "OF o" cierra solo la salida: dos personas pueden reservar a la vez salidas distintas del mismo tour.
    // "FOR SHARE OF t" no estorba a otras reservas, pero hace esperar a quien quiera eliminar el tour; y si ya
    // lo estaban eliminando, PostgreSQL vuelve a mirar deleted_at al terminar la espera. Lo mismo con cancelled_at
    // si el autor estaba cancelando la salida.
    private static final String LOCK_OCCURRENCE_SQL = """
            SELECT t.id, t.author_id, o.capacity, t.price,
                   o.id AS occurrence_id, o.occurrence_date, o.start_time, o.end_time, o.time_zone
            FROM tour_occurrences o
            JOIN tours t ON t.id = o.tour_id
            WHERE o.id = :occurrenceId AND o.cancelled_at IS NULL AND t.deleted_at IS NULL
            FOR UPDATE OF o
            FOR SHARE OF t
            """;
    private static final String FIND_DEPARTURES_SQL = """
            SELECT o.id, o.occurrence_date, o.start_time, o.end_time, o.time_zone
            FROM tour_occurrences o
            WHERE o.id IN (:occurrenceIds)
            """;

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
    public Optional<TourBookingTarget> lockOccurrenceForBooking(UUID occurrenceId) {
        Objects.requireNonNull(occurrenceId, "El identificador de la salida no puede ser nulo.");

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(LOCK_OCCURRENCE_SQL)
                .setParameter("occurrenceId", occurrenceId)
                .getResultList();

        if (rows.isEmpty()) {
            return Optional.empty();
        }

        Object[] row = rows.getFirst();
        return Optional.of(new TourBookingTarget(
                (UUID) row[0],
                (UUID) row[1],
                ((Number) row[2]).intValue(),
                (BigDecimal) row[3],
                toDeparture(row, 4)
        ));
    }

    /**
     * Convierte en Departure cinco columnas seguidas de una fila, a partir de la posición "from".
     */
    private static Departure toDeparture(Object[] row, int from) {
        return new Departure(
                (UUID) row[from],
                (LocalDate) row[from + 1],
                (LocalTime) row[from + 2],
                (LocalTime) row[from + 3],
                ZoneId.of((String) row[from + 4])
        );
    }

    /**
     * Completa varias reservas con los datos de su salida usando una sola consulta.
     */
    private List<Booking> withDepartures(List<BookingJpaEntity> entities) {
        List<UUID> occurrenceIds = entities.stream()
                .map(BookingJpaEntity::getOccurrenceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<UUID, Departure> departures = new HashMap<>();
        if (!occurrenceIds.isEmpty()) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery(FIND_DEPARTURES_SQL)
                    .setParameter("occurrenceIds", occurrenceIds)
                    .getResultList();
            for (Object[] row : rows) {
                departures.put((UUID) row[0], toDeparture(row, 0));
            }
        }
        return entities.stream()
                .map(e -> BookingPersistenceMapper.toDomain(
                        e, e.getOccurrenceId() == null ? null : departures.get(e.getOccurrenceId())
                ))
                .toList();
    }

    private Booking withDeparture(BookingJpaEntity entity) {
        return withDepartures(List.of(entity)).getFirst();
    }

    @Override
    public int countConfirmedSeatsByOccurrenceId(UUID occurrenceId) {
        Objects.requireNonNull(occurrenceId, "El identificador de la salida no puede ser nulo.");
        return springDataBookingRepository.sumSeatsByOccurrenceIdAndStatus(occurrenceId, BookingStatus.CONFIRMED);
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
            existing.updateStatus(booking.getStatus(), booking.getCancellation(), booking.getUpdatedAt());
            return BookingPersistenceMapper.toDomain(
                    springDataBookingRepository.saveAndFlush(existing), booking.getDeparture()
            );
        }

        try {
            BookingJpaEntity saved = springDataBookingRepository.saveAndFlush(
                    BookingPersistenceMapper.toEntity(booking)
            );
            return BookingPersistenceMapper.toDomain(saved, booking.getDeparture());
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex);
        }
    }

    @Override
    public Optional<Booking> findById(UUID bookingId) {
        Objects.requireNonNull(bookingId, "El identificador de la reserva no puede ser nulo.");
        return springDataBookingRepository.findById(bookingId).map(this::withDeparture);
    }

    @Override
    public Optional<Booking> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey) {
        Objects.requireNonNull(userId, "El identificador del usuario no puede ser nulo.");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return springDataBookingRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey.strip())
                .map(this::withDeparture);
    }

    @Override
    public List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId, int limit) {
        Objects.requireNonNull(userId, "El identificador del usuario no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite de resultados debe ser mayor que cero.");
        }
        return withDepartures(
                springDataBookingRepository.findByUserIdOrderByCreatedAtDesc(userId, Limit.of(limit))
        );
    }

    @Override
    public List<Booking> lockConfirmedByOccurrenceIds(Collection<UUID> occurrenceIds) {
        return withDepartures(springDataBookingRepository
                .findByOccurrenceIdInAndStatusOrderById(occurrenceIds, BookingStatus.CONFIRMED));
    }

    @Override
    public Map<UUID, BookedTour> findToursByIds(Collection<UUID> tourIds) {
        if (tourIds == null || tourIds.isEmpty()) {
            return Map.of();
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager
                .createNativeQuery("SELECT id, name, deleted_at IS NOT NULL FROM tours WHERE id IN (:ids)")
                .setParameter("ids", tourIds)
                .getResultList();
        return rows.stream().collect(Collectors.toMap(
                row -> (UUID) row[0],
                row -> new BookedTour((String) row[1], (Boolean) row[2])
        ));
    }

    /**
     * Si PostgreSQL rechaza la reserva por clave de idempotencia repetida, lo convierte en una
     * excepción con significado. Cualquier otro error se devuelve tal cual.
     */
    private RuntimeException translateConstraintViolation(DataIntegrityViolationException ex) {
        return ConstraintViolationTranslator.translate(
                ex,
                Map.of(UK_BOOKINGS_USER_IDEMPOTENCY, () -> new IdempotencyConflictException(
                        "Ya existe una reserva procesada con esta clave de idempotencia."
                ))
        );
    }
}
