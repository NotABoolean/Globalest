package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.ForceMajeure;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para que un autor cancele una salida de su tour.
 *
 * <p>Por dentro: la implementa CancelDepartureService.
 */
public interface CancelDepartureUseCase {
    /**
     * forceMajeure es null si no se alega. Hace falta con menos de 7 días y plazas reservadas.
     */
    void cancel(UUID tourId, UUID occurrenceId, UUID requesterId, ForceMajeure forceMajeure);
}
