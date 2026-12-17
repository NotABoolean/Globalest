package com.sebas.globalest.booking.domain.port.in;

import java.util.UUID;

public record CreateBookingCommand(UUID tourId, UUID userId, int seats, String idempotencyKey) {}
