package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.TourOccurrence;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public interface ManageTourOccurrencesUseCase {
    TourOccurrence addOccurrence(
            UUID tourId,
            UUID requesterId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity
    );

    List<TourOccurrence> listOccurrences(UUID tourId);
}
