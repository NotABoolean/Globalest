package com.sebas.globalest.place.domain.port.out;

import com.sebas.globalest.place.domain.model.Place;

import java.util.Optional;

/**
 * Qué es: quien sabe dónde está cada lugar.
 *
 * <p>Para qué sirve: el dominio no sabe que detrás hay un servicio de internet. Cambiarlo por otro es
 * escribir otro adaptador.
 *
 * <p>Por dentro: la implementa NominatimPlaceProvider.
 */
public interface PlaceProvider {
    Optional<Place> lookUp(String query);

    default Optional<Place> lookUp(String query, String language) {
        return lookUp(query);
    }
}
