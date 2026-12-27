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

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Qué es: el servicio que convierte el nombre de un lugar en un punto del mapa.
 *
 * <p>Para qué sirve: pregunta lo menos posible al servicio de mapas, que es gratuito y tiene un límite.
 *
 * <p>Por dentro: mira si ya se buscó (normalizando mayúsculas, espacios y tildes, y separando por
 * idioma); si no, espera su turno, vuelve a mirar (quizá quien iba delante buscaba lo mismo) y solo
 * entonces pregunta.
 */
@Service
public class FindPlaceService implements FindPlaceUseCase {

    private static final int MAX_LENGTH = 100;
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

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
        return findInternal(text, null);
    }

    @Override
    public Place find(String text, String language) {
        return findInternal(text, normalizeLanguage(language));
    }

    private Place findInternal(String text, String lang) {
        String query = normalize(text);
        Optional<PlaceLookup> cached = lang == null ? cache.get(query) : cache.get(query, lang);
        return cached
                .orElseGet(() -> searchInTurn(query, lang))
                .place()
                .orElseThrow(PlaceNotFoundException::new);
    }

    private PlaceLookup searchInTurn(String query, String lang) {
        if (!turn.await()) {
            throw new PlaceSearchUnavailableException(null);
        }
        Optional<PlaceLookup> foundMeanwhile = lang == null ? cache.get(query) : cache.get(query, lang);
        if (foundMeanwhile.isPresent()) {
            return foundMeanwhile.get();
        }
        var lookup = new PlaceLookup(lang == null ? provider.lookUp(query) : provider.lookUp(query, lang));
        if (lang == null) {
            cache.put(query, lookup);
        } else {
            cache.put(query, lang, lookup);
        }
        return lookup;
    }

    /**
     * "  MÁLAGA " y "malaga" son la misma búsqueda y comparten entrada en caché.
     */
    private static String normalize(String text) {
        String stripped = text == null ? "" : text.strip().replaceAll("\\s+", " ");
        if (stripped.isEmpty() || stripped.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Escribe un lugar de entre 1 y 100 caracteres.");
        }
        if (stripped.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("El lugar contiene caracteres no permitidos.");
        }
        String decomposed = Normalizer.normalize(stripped, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static String normalizeLanguage(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return "es";
        }
        String primary = acceptLanguage.split(",")[0].split(";")[0].split("[-_]")[0]
                .strip().toLowerCase(Locale.ROOT);
        return switch (primary) {
            case "es", "ca", "en", "it", "de", "fr", "pt" -> primary;
            default -> "es";
        };
    }
}
