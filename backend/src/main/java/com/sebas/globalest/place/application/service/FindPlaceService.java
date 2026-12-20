package com.sebas.globalest.place.application.service;

import com.sebas.globalest.place.domain.exception.PlaceNotFoundException;
import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.model.PlaceLookup;
import com.sebas.globalest.place.domain.port.in.FindPlaceUseCase;
import com.sebas.globalest.place.domain.port.out.PlaceCache;
import com.sebas.globalest.place.domain.port.out.PlaceProvider;
import com.sebas.globalest.place.domain.port.out.PlaceSearchTurn;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

/**
 * Qué es: el servicio que convierte el nombre de un lugar en un punto del mapa.
 *
 * <p>Para qué sirve: pregunta lo menos posible al servicio de mapas, que es gratuito y tiene un límite.
 *
 * <p>Por dentro: mira si ya se buscó; si no, espera su turno, vuelve a mirar (quizá quien iba delante
 * buscaba lo mismo) y solo entonces pregunta.
 */
@Service
public class FindPlaceService implements FindPlaceUseCase {

    private static final int MAX_LENGTH = 100;

    private final PlaceCache cache;
    private final PlaceSearchTurn turn;
    private final PlaceProvider provider;

    public FindPlaceService(PlaceCache cache, PlaceSearchTurn turn, PlaceProvider provider) {
        this.cache = cache;
        this.turn = turn;
        this.provider = provider;
    }

    @Override
    public Place find(String text) {
        String query = normalize(text);
        return cache.get(query)
                .orElseGet(() -> searchInTurn(query))
                .place()
                .orElseThrow(PlaceNotFoundException::new);
    }

    private PlaceLookup searchInTurn(String query) {
        if (!turn.await()) {
            throw new PlaceSearchUnavailableException(null);
        }
        Optional<PlaceLookup> foundMeanwhile = cache.get(query);
        if (foundMeanwhile.isPresent()) {
            return foundMeanwhile.get();
        }
        var lookup = new PlaceLookup(provider.lookUp(query));
        cache.put(query, lookup);
        return lookup;
    }

    /**
     * "  MADRID " y "madrid" son la misma búsqueda.
     */
    private static String normalize(String text) {
        String query = text == null ? "" : text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        if (query.isEmpty() || query.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Escribe un lugar de entre 1 y 100 caracteres.");
        }
        if (query.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("El lugar contiene caracteres no permitidos.");
        }
        return query;
    }
}
