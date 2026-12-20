package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con un horario.
 *
 * <p>Para qué sirve: es una copia del horario pensada para el cliente. Las horas son las del lugar del
 * tour; startsAt es el momento exacto, para comparar con el reloj del cliente.
 */
public record OccurrenceResponseDto(
        UUID id,
        UUID tourId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        int capacity,
        int availableSeats,
        String timeZone,
        Instant startsAt
) {
    public static OccurrenceResponseDto from(TourOccurrenceAvailability item) {
        TourOccurrence occurrence = item.occurrence();
        return new OccurrenceResponseDto(
                occurrence.id(),
                occurrence.tourId(),
                occurrence.date(),
                occurrence.startTime(),
                occurrence.endTime(),
                occurrence.capacity(),
                item.availableSeats(),
                occurrence.timeZone().getId(),
                occurrence.startsAt()
        );
    }
}
