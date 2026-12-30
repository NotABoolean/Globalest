package com.sebas.globalest.assistant.domain.port.out;

import com.sebas.globalest.assistant.domain.model.Picks;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.tour.domain.model.Tour;

import java.util.List;

/**
 * Qué es: el puerto que elige entre varios tours y explica por qué.
 *
 * <p>Para qué sirve: detrás hay un modelo de lenguaje. Lo que devuelve no es de fiar hasta comprobarlo.
 */
public interface TourPicker {

    /**
     * Elige de cero a tres tours. Lanza AssistantUnavailableException si no hay respuesta que entender.
     */
    Picks pick(TravelerWish wish, List<Tour> candidates);
}
