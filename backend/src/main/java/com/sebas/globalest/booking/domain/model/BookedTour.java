package com.sebas.globalest.booking.domain.model;

/**
 * Qué es: lo que una reserva recuerda de su tour: cómo se llamaba y si su autor lo ha retirado.
 *
 * <p>Para qué sirve: la ficha de un tour retirado ya no se puede abrir, pero quien lo reservó tiene que
 * saber qué era y por qué se canceló.
 */
public record BookedTour(String name, boolean removed) {
}
