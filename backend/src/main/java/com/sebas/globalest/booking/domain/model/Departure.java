package com.sebas.globalest.booking.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Qué es: la salida que se reserva: qué día, a qué hora y en qué zona horaria.
 *
 * <p>Para qué sirve: es la parte de TourOccurrence que el módulo de reservas necesita. Así no depende
 * del módulo de tours.
 */
public record Departure(
        UUID occurrenceId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        ZoneId timeZone
) {
    public Departure {
        if (occurrenceId == null || date == null || startTime == null || endTime == null || timeZone == null) {
            throw new IllegalArgumentException("Los datos de la salida no pueden ser nulos.");
        }
    }

    /**
     * El momento exacto en que empieza, igual para todo el mundo.
     */
    public Instant startsAt() {
        return ZonedDateTime.of(date, startTime, timeZone).toInstant();
    }
}
