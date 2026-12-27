package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

/**
 * Qué es: lo que un tour necesita de las reservas cuando su autor cancela.
 *
 * <p>Para qué sirve: las reservas ya dependen de los tours. Si los tours dependieran también de las
 * reservas habría un ciclo; así, el tour solo dice lo que necesita y no sabe quién lo hace.
 *
 * <p>Por dentro: la implementa CancelTourBookingsService, en el módulo de reservas.
 */
public interface TourBookingsPort {
    /**
     * Cancela las reservas confirmadas de esas salidas. category es null si no hubo causa mayor.
     */
    void cancelBookingsOf(
            Collection<UUID> occurrenceIds,
            CancellationReason reason,
            CancellationCategory category,
            Instant now
    );
}
