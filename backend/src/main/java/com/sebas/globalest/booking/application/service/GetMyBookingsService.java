package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.model.BookedTour;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.port.in.GetMyBookingsUseCase;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que lista las reservas de un usuario.
 *
 * <p>Para qué sirve: alimenta la pestaña "Reservas", de la más nueva a la más antigua y con un máximo
 * de 50.
 */
@Service
@Transactional(readOnly = true)
public class GetMyBookingsService implements GetMyBookingsUseCase {

    public static final int MAX_LIMIT = 50;

    private final BookingRepository bookingRepository;

    public GetMyBookingsService(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    @Override
    public List<Booking> findByUser(UUID userId, int limit) {
        Objects.requireNonNull(userId, "El identificador del usuario es obligatorio.");
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite de reservas debe estar entre 1 y 50.");
        }
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, limit);
    }

    @Override
    public Map<UUID, BookedTour> findTours(List<Booking> bookings) {
        return bookingRepository.findToursByIds(bookings.stream().map(Booking::getTourId).distinct().toList());
    }
}
