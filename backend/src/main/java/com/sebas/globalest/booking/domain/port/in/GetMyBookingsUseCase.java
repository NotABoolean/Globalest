package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

import java.util.List;
import java.util.UUID;

public interface GetMyBookingsUseCase {
    List<Booking> findByUser(UUID userId, int limit);
}
