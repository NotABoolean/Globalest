package com.sebas.globalest.assistant.domain.model;

/**
 * Qué es: quién ha resuelto la frase del viajero.
 *
 * <p>Por dentro: SEARCH es el buscador de siempre, MODEL es la IA y NOTHING significa que ningún tour se
 * parecía lo suficiente como para preguntarle.
 */
public enum Route {
    SEARCH, MODEL, NOTHING
}
