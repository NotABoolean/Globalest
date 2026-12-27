package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;

import java.util.List;

/**
 * Qué es: la puerta de entrada para ver los tours visitados hace poco.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa GetTourHistoryService.
 */
public interface GetTourHistoryUseCase {
    List<Tour> getRecentHistory(ViewerId viewer, int limit);
}
