package com.sebas.globalest.booking.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con los datos de una reserva.
 *
 * <p>Para qué sirve: decide qué se enseña. La clave de idempotencia se queda dentro.
 */
public record BookingResponseDto(
        UUID id,
        UUID tourId,
        UUID userId,
        int seats,
        BigDecimal totalPrice,
        BookingStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static BookingResponseDto from(Booking booking) {
        return new BookingResponseDto(
                booking.getId(),
                booking.getTourId(),
                booking.getUserId(),
                booking.getSeats(),
                booking.getTotalPrice(),
                booking.getStatus(),
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }
}
