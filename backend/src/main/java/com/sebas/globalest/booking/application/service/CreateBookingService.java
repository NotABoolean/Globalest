package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.in.CreateBookingCommand;
import com.sebas.globalest.booking.domain.port.in.CreateBookingUseCase;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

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
        Objects.requireNonNull(command.tourId(), "El identificador del tour es obligatorio.");
        Objects.requireNonNull(command.userId(), "El identificador del usuario es obligatorio.");

        String normalizedKey = (command.idempotencyKey() == null || command.idempotencyKey().isBlank())
                ? null
                : command.idempotencyKey().strip();

        TourBookingTarget target = bookingRepository.lockTourForBooking(command.tourId())
                .orElseThrow(() -> new TourNotFoundException(command.tourId()));

        if (normalizedKey != null) {
            Optional<Booking> existingOpt = bookingRepository.findByUserIdAndIdempotencyKey(
                    command.userId(),
                    normalizedKey
            );
            if (existingOpt.isPresent()) {
                Booking existing = existingOpt.get();
                if (existing.getTourId().equals(command.tourId()) && existing.getSeats() == command.seats()) {
                    return existing;
                }
                throw new IdempotencyConflictException(
                        "La clave de idempotencia ya fue utilizada para una reserva diferente."
                );
            }
        }

        int confirmedSeats = bookingRepository.countConfirmedSeatsByTourId(target.tourId());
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
