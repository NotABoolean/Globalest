package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para ver la ficha de un tour.
 *
 * <p>Para qué sirve: recibe también quién mira, para apuntar la visita.
 *
 * <p>Por dentro: la implementa GetTourDetailService.
 */
public interface GetTourDetailUseCase {
    Tour getById(UUID tourId, ViewerId viewer);

    /**
     * Lee la ficha pública sin registrar visita en Redis (usado por endpoints SEO para bots).
     */
    default Tour getPublicTour(UUID tourId) {
        return getById(tourId, null);
    }
}
