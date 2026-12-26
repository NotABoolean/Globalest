package com.sebas.globalest.shared.infrastructure.cache;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Objects;

/**
 * Qué es: un contenedor tipado para el cliente de Redis dedicado a caché desechable.
 *
 * <p>Para qué sirve: permite separar el Redis de sesiones/seguridad ({@code noeviction} + AOF) del
 * Redis de caché ({@code allkeys-lru}) sin crear dos beans {@code StringRedisTemplate} que choquen
 * por ambigüedad.
 */
public final class CacheRedisClient {

    private final StringRedisTemplate template;

    public CacheRedisClient(StringRedisTemplate template) {
        this.template = Objects.requireNonNull(template, "StringRedisTemplate de caché es obligatorio.");
    }

    public StringRedisTemplate template() {
        return template;
    }
}
