package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.in.CreateBookingCommand;
import com.sebas.globalest.booking.domain.port.in.CreateBookingUseCase;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.tour.domain.exception.OccurrenceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Qué es: el servicio que crea una reserva.
 *
 * <p>Para qué sirve: garantiza dos cosas: que no se vendan más plazas de las que hay y que un doble
 * clic no reserve dos veces.
 *
 * <p>Por dentro: bloquea la salida, mira si esta petición ya se había atendido, cuenta las plazas
 * ocupadas y guarda. Todo ocurre en una sola transacción.
 */
@Service
public class CreateBookingService implements CreateBookingUseCase {

    private final BookingRepository bookingRepository;
    private final Clock clock;

    public CreateBookingService(BookingRepository bookingRepository, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Booking create(CreateBookingCommand command) {
        Objects.requireNonNull(command, "El comando de reserva no puede ser nulo.");
        Objects.requireNonNull(command.occurrenceId(), "El identificador de la salida es obligatorio.");
        Objects.requireNonNull(command.userId(), "El identificador del usuario es obligatorio.");

        String normalizedKey = (command.idempotencyKey() == null || command.idempotencyKey().isBlank())
                ? null
                : command.idempotencyKey().strip();

        // Cierra la salida con llave hasta que termine la transacción. Si dos personas quieren la última
        // plaza, la segunda espera aquí y después ve las plazas ya actualizadas.
        TourBookingTarget target = bookingRepository.lockOccurrenceForBooking(command.occurrenceId())
                .orElseThrow(() -> new OccurrenceNotFoundException(command.occurrenceId()));

        // La clave de idempotencia identifica el intento. Si llega repetida con los mismos datos,
        // devolvemos la reserva que ya existía; con datos distintos, es un error.
        if (normalizedKey != null) {
            Optional<Booking> existingOpt = bookingRepository.findByUserIdAndIdempotencyKey(
                    command.userId(),
                    normalizedKey
            );
            if (existingOpt.isPresent()) {
                Booking existing = existingOpt.get();
                boolean sameDeparture = existing.getDeparture() != null
                        && existing.getDeparture().occurrenceId().equals(command.occurrenceId());
                if (sameDeparture && existing.getSeats() == command.seats()) {
                    return existing;
                }
                throw new IdempotencyConflictException(
                        "La clave de idempotencia ya fue utilizada para una reserva diferente."
                );
            }
        }

        int confirmedSeats = bookingRepository.countConfirmedSeatsByOccurrenceId(
                target.departure().occurrenceId()
        );
        Booking booking = Booking.create(
                target,
                command.userId(),
                command.seats(),
                confirmedSeats,
                normalizedKey,
                Instant.now(clock)
        );
        return bookingRepository.save(booking);
    }
}
