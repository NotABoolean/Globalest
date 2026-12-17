package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

import java.util.UUID;

public interface CancelBookingUseCase {
    Booking cancel(UUID bookingId, UUID requesterId);
}
