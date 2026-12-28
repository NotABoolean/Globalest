package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Qué es: una salida, es decir, un día y una hora concretos en que se hace un tour.
 *
 * <p>Para qué sirve: un mismo tour puede tener muchas salidas, cada una con sus plazas.
 *
 * <p>Por dentro: comprueba que termine después de empezar. Por eso no admite horarios que crucen la
 * medianoche. La fecha y las horas son las del lugar del tour; timeZone dice cuál es ese lugar.
 */
public record TourOccurrence(
        UUID id,
        UUID tourId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        int capacity,
        ZoneId timeZone
) {
    public TourOccurrence {
        if (id == null || tourId == null || date == null || startTime == null || endTime == null
                || timeZone == null) {
            throw new IllegalArgumentException("Los campos obligatorios del horario del tour no pueden ser nulos.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("La capacidad del horario debe ser mayor que cero.");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }
    }

    /**
     * Crea una salida nueva. No puede haber empezado ya: nadie podría reservarla.
     */
    public static TourOccurrence create(
            UUID tourId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity,
            ZoneId timeZone,
            Instant now
    ) {
        var occurrence = new TourOccurrence(
                UuidV7.generate(), tourId, date, startTime, endTime, capacity, timeZone
        );
        if (!occurrence.startsAt().isAfter(now)) {
            throw new IllegalArgumentException("La fecha y la hora de la salida ya han pasado.");
        }
        return occurrence;
    }

    /**
     * El momento exacto en que empieza, igual para todo el mundo.
     */
    public Instant startsAt() {
        return ZonedDateTime.of(date, startTime, timeZone).toInstant();
    }

    /**
     * El momento exacto en que termina.
     */
    public Instant endsAt() {
        return ZonedDateTime.of(date, endTime, timeZone).toInstant();
    }
}
