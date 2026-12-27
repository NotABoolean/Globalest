package com.sebas.globalest.place.domain.port.out;

/**
 * Qué es: la cola para preguntar al servicio de mapas.
 *
 * <p>Para qué sirve: ese servicio admite una petición por segundo, sumando las de todos los usuarios.
 *
 * <p>Por dentro: la implementa RedisPlaceSearchTurn.
 */
public interface PlaceSearchTurn {
    /**
     * Espera hasta que toque. Devuelve false si hay demasiada cola.
     */
    boolean await();
}
