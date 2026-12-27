package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: la puerta de entrada para añadir y consultar horarios.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa ManageTourOccurrencesService.
 */
public interface ManageTourOccurrencesUseCase {
    TourOccurrence addOccurrence(
            UUID tourId,
            UUID requesterId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity
    );

    /**
     * Las salidas del tour, con las plazas que quedan en cada una.
     */
    List<TourOccurrenceAvailability> listOccurrences(UUID tourId);
}
