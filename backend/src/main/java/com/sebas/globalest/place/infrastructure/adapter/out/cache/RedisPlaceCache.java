package com.sebas.globalest.place.infrastructure.adapter.out.cache;

import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.model.PlaceLookup;
import com.sebas.globalest.place.domain.port.out.PlaceCache;
import com.sebas.globalest.shared.infrastructure.cache.CacheRedisClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;

/**
 * Qué es: los lugares ya buscados, guardados en Redis.
 *
 * <p>Para qué sirve: la segunda persona que busque "Madrid" en el mismo idioma recibe la respuesta al
 * momento. Separar la clave por idioma evita que un usuario en español contamine la caché de quien
 * busca en catalán o inglés.
 *
 * <p>Por dentro: guarda cada lugar 30 días, porque las ciudades no se mueven. Si no existe lo recuerda
 * solo un día, con un texto vacío, por si se añade al mapa.
 */
@Component
public class RedisPlaceCache implements PlaceCache {

    private static final Logger log = LoggerFactory.getLogger(RedisPlaceCache.class);
    private static final String KEY_PREFIX = "globalest:place:v2:";
    private static final String DEFAULT_LANG = "es";
    private static final Duration FOUND_TTL = Duration.ofDays(30);
    private static final Duration MISSING_TTL = Duration.ofDays(1);

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;

    public RedisPlaceCache(StringRedisTemplate redisTemplate, JsonMapper jsonMapper) {
        this.redisTemplate = redisTemplate;
        this.jsonMapper = jsonMapper;
    }

    @Autowired
    public RedisPlaceCache(CacheRedisClient cacheRedisClient, JsonMapper jsonMapper) {
        this(cacheRedisClient.template(), jsonMapper);
    }

    @Override
    public Optional<PlaceLookup> get(String query) {
        return get(query, DEFAULT_LANG);
    }

    @Override
    public Optional<PlaceLookup> get(String query, String language) {
        try {
            String json = redisTemplate.opsForValue().get(cacheKey(query, language));
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(new PlaceLookup(
                    json.isEmpty() ? Optional.empty() : Optional.of(jsonMapper.readValue(json, Place.class))
            ));
        } catch (DataAccessException | JacksonException ex) {
            log.warn("Place cache could not be read", ex);
            return Optional.empty();
        }
    }

    @Override
    public void put(String query, PlaceLookup lookup) {
        put(query, DEFAULT_LANG, lookup);
    }

    @Override
    public void put(String query, String language, PlaceLookup lookup) {
        try {
            redisTemplate.opsForValue().set(
                    cacheKey(query, language),
                    lookup.place().map(jsonMapper::writeValueAsString).orElse(""),
                    lookup.place().isPresent() ? FOUND_TTL : MISSING_TTL
            );
        } catch (DataAccessException | JacksonException ex) {
            log.warn("Place cache could not be written", ex);
        }
    }

    private static String cacheKey(String query, String language) {
        String lang = (language == null || language.isBlank()) ? DEFAULT_LANG : language;
        return KEY_PREFIX + lang + ":" + query;
    }
}
