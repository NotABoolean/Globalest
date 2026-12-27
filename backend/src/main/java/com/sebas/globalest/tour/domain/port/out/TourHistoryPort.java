package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.ViewerId;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para recordar qué tours ha visto cada persona.
 *
 * <p>Para qué sirve: el dominio no sabe que detrás hay Redis.
 *
 * <p>Por dentro: la implementa RedisTourHistoryAdapter.
 */
public interface TourHistoryPort {
    void recordView(ViewerId viewer, UUID tourId, Instant viewedAt);
    List<UUID> getRecentTourIds(ViewerId viewer, int limit);
    void forget(ViewerId viewer);
}
