package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: por qué se canceló una reserva o una salida.
 *
 * <p>Para qué sirve: dice también quién lo hizo. TRAVELER_CANCELLED es de quien reservó; los demás, de quien
 * organiza el tour. No se enseña tal cual: así nadie sabe si el autor retiró el tour o cerró su cuenta.
 */
public enum CancellationReason {
    TRAVELER_CANCELLED, DEPARTURE_CANCELLED, TOUR_WITHDRAWN, ACCOUNT_CLOSED
}
