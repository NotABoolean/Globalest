package com.sebas.globalest.booking.domain.port.in;

import com.sebas.globalest.booking.domain.model.Booking;

public interface CreateBookingUseCase {
    Booking create(CreateBookingCommand command);
}
