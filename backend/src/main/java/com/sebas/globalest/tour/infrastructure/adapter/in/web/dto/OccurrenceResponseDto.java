package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourOccurrence;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record OccurrenceResponseDto(
        UUID id,
        UUID tourId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        int capacity
) {
    public static OccurrenceResponseDto from(TourOccurrence occurrence) {
        return new OccurrenceResponseDto(
                occurrence.id(),
                occurrence.tourId(),
                occurrence.date(),
                occurrence.startTime(),
                occurrence.endTime(),
                occurrence.capacity()
        );
    }
}
