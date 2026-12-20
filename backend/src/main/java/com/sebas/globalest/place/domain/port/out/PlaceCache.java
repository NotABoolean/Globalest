package com.sebas.globalest.place.domain.port.out;

import com.sebas.globalest.place.domain.model.PlaceLookup;

import java.util.Optional;

/**
 * Qué es: la memoria de las búsquedas ya hechas.
 *
 * <p>Por dentro: la implementa RedisPlaceCache. Es una ayuda: si falla, se comporta como si estuviera
 * vacía.
 */
public interface PlaceCache {
    Optional<PlaceLookup> get(String query);
    void put(String query, PlaceLookup lookup);
}
