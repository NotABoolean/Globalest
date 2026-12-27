package com.sebas.globalest.booking.domain.model;

import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;

import java.time.Instant;

/**
 * Qué es: cuándo y por qué se canceló una reserva.
 *
 * <p>Para qué sirve: el viajero puede saber qué pasó. category solo existe si el autor alegó causa mayor.
 */
public record Cancellation(Instant at, CancellationReason reason, CancellationCategory category) {
    public Cancellation {
        if (at == null || reason == null) {
            throw new IllegalArgumentException("Una cancelación necesita fecha y motivo.");
        }
    }
}
