package com.sebas.globalest.tour.domain.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: lo que un tour necesita de las reservas cuando su autor lo elimina.
 *
 * <p>Para qué sirve: las reservas ya dependen de los tours. Si los tours dependieran también de las
 * reservas habría un ciclo; así, el tour solo dice lo que necesita y no sabe quién lo hace.
 *
 * <p>Por dentro: la implementa CancelTourBookingsService, en el módulo de reservas.
 */
public interface TourBookingsPort {
    /**
     * Cancela las reservas confirmadas de las salidas que aún no han empezado.
     */
    void cancelUpcoming(UUID tourId, Instant now);
}
