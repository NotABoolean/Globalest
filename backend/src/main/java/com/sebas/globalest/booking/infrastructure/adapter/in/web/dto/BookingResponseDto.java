package com.sebas.globalest.booking.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.booking.domain.model.BookedTour;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Departure;

import com.sebas.globalest.booking.domain.model.Cancellation;
import com.sebas.globalest.tour.domain.model.CancellationCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con los datos de una reserva.
 *
 * <p>Para qué sirve: decide qué se enseña. La clave de idempotencia se queda dentro. departure es null
 * en las reservas antiguas, de cuando no se elegía fecha. tourName y tourRemoved solo van en la lista de
 * reservas: hacen falta cuando la ficha del tour ya no se puede abrir. Los tres últimos campos son null si no
 * está cancelada o si se canceló antes de que se guardara el motivo.
 */
public record BookingResponseDto(
        UUID id,
        UUID tourId,
        String tourName,
        boolean tourRemoved,
        DepartureDto departure,
        UUID userId,
        int seats,
        BigDecimal totalPrice,
        BookingStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant cancellableUntil,
        Instant cancelledAt,
        CancelReason cancelReason,
        CancellationCategory cancelCategory
) {
    /**
     * El motivo que ve el viajero. TOUR_UNAVAILABLE no aclara si el autor retiró el tour o cerró su cuenta.
     */
    public enum CancelReason {
        TRAVELER_CANCELLED, DEPARTURE_CANCELLED, FORCE_MAJEURE, TOUR_UNAVAILABLE;

        static CancelReason from(Cancellation cancellation) {
            if (cancellation == null) {
                return null;
            }
            if (cancellation.category() != null) {
                return FORCE_MAJEURE;
            }
            return switch (cancellation.reason()) {
                case TRAVELER_CANCELLED -> TRAVELER_CANCELLED;
                case DEPARTURE_CANCELLED -> DEPARTURE_CANCELLED;
                case TOUR_WITHDRAWN, ACCOUNT_CLOSED -> TOUR_UNAVAILABLE;
            };
        }
    }

    /**
     * La salida reservada, con las horas del lugar del tour.
     */
    public record DepartureDto(
            UUID occurrenceId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            String timeZone,
            Instant startsAt
    ) {
        static DepartureDto from(Departure departure) {
            return departure == null ? null : new DepartureDto(
                    departure.occurrenceId(),
                    departure.date(),
                    departure.startTime(),
                    departure.endTime(),
                    departure.timeZone().getId(),
                    departure.startsAt()
            );
        }
    }

    public static BookingResponseDto from(Booking booking) {
        return from(booking, null);
    }

    public static BookingResponseDto from(Booking booking, BookedTour tour) {
        Cancellation cancellation = booking.getCancellation();
        return new BookingResponseDto(
                booking.getId(),
                booking.getTourId(),
                tour == null ? null : tour.name(),
                tour != null && tour.removed(),
                DepartureDto.from(booking.getDeparture()),
                booking.getUserId(),
                booking.getSeats(),
                booking.getTotalPrice(),
                booking.getStatus(),
                booking.getCreatedAt(),
                booking.getUpdatedAt(),
                booking.cancellableUntil(),
                cancellation == null ? null : cancellation.at(),
                CancelReason.from(cancellation),
                cancellation == null ? null : cancellation.category()
        );
    }
}
