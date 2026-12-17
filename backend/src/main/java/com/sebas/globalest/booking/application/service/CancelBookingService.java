package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.exception.BookingNotFoundException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.port.in.CancelBookingUseCase;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class CancelBookingService implements CancelBookingUseCase {

    private final BookingRepository bookingRepository;
    private final Clock clock;

    public CancelBookingService(BookingRepository bookingRepository, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Booking cancel(UUID bookingId, UUID requesterId) {
        Objects.requireNonNull(bookingId, "El identificador de la reserva es obligatorio.");
        Objects.requireNonNull(requesterId, "El identificador del solicitante es obligatorio.");

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException(bookingId));

        booking.cancel(requesterId, Instant.now(clock));
        return bookingRepository.save(booking);
    }
}
