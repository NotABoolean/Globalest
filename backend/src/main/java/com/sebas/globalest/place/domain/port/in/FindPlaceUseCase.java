package com.sebas.globalest.place.domain.port.in;

import com.sebas.globalest.place.domain.model.Place;

/**
 * Qué es: la puerta de entrada para buscar un lugar por su nombre.
 *
 * <p>Por dentro: la implementa FindPlaceService.
 */
public interface FindPlaceUseCase {
    Place find(String text);

    default Place find(String text, String language) {
        return find(text);
    }
}
