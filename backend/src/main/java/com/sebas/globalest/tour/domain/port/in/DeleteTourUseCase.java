package com.sebas.globalest.tour.domain.port.in;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para que un autor elimine su tour.
 *
 * <p>Por dentro: la implementa DeleteTourService.
 */
public interface DeleteTourUseCase {
    void delete(UUID tourId, UUID requesterId);
}
