package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;

/**
 * Qué es: la puerta de entrada para publicar un tour.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa CreateTourService.
 */
public interface CreateTourUseCase {
    Tour create(CreateTourCommand command);
}
