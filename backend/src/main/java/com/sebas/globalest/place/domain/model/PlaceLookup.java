package com.sebas.globalest.place.domain.model;

import java.util.Optional;

/**
 * Qué es: la respuesta que ya conocemos para una búsqueda.
 *
 * <p>Para qué sirve: distingue "ya se buscó y no existe" (place vacío) de "nunca se ha buscado". Así
 * tampoco se repiten las búsquedas que no encontraron nada.
 */
public record PlaceLookup(Optional<Place> place) {
}
