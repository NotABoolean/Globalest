package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record TourOccurrence(
        UUID id,
        UUID tourId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        int capacity
) {
    public TourOccurrence {
        if (id == null || tourId == null || date == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException("Los campos obligatorios del horario del tour no pueden ser nulos.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("La capacidad del horario debe ser mayor que cero.");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }
    }

    public static TourOccurrence create(
            UUID tourId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity
    ) {
        return new TourOccurrence(UuidV7.generate(), tourId, date, startTime, endTime, capacity);
    }
}
