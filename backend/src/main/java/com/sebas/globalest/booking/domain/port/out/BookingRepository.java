package com.sebas.globalest.booking.domain.port.out;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository {
    Optional<TourBookingTarget> lockTourForBooking(UUID tourId);
    int countConfirmedSeatsByTourId(UUID tourId);
    Booking save(Booking booking);
    Optional<Booking> findById(UUID bookingId);
    Optional<Booking> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);
    List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId, int limit);
}
