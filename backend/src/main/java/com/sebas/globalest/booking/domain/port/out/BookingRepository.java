package com.sebas.globalest.booking.domain.port.out;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para guardar y buscar reservas.
 *
 * <p>Para qué sirve: el dominio no sabe que detrás hay PostgreSQL.
 *
 * <p>Por dentro: la implementa BookingPostgresAdapter.
 */
public interface BookingRepository {
    /**
     * Busca la salida y la bloquea hasta que acabe la transacción. Hay que llamarlo antes de contar
     * plazas.
     */
    Optional<TourBookingTarget> lockOccurrenceForBooking(UUID occurrenceId);
    int countConfirmedSeatsByOccurrenceId(UUID occurrenceId);
    Booking save(Booking booking);
    Optional<Booking> findById(UUID bookingId);
    Optional<Booking> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);
    List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId, int limit);
}
