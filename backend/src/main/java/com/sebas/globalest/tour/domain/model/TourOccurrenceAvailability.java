package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: una salida junto con las plazas que ya están reservadas.
 *
 * <p>Para qué sirve: enseñar cuántas quedan libres sin guardar ese número: se calcula siempre a partir
 * de las reservas, así que no puede quedarse anticuado.
 */
public record TourOccurrenceAvailability(TourOccurrence occurrence, int reservedSeats) {

    public int availableSeats() {
        return Math.max(0, occurrence.capacity() - reservedSeats);
    }
}
