package com.sebas.globalest.place.infrastructure.adapter.out.cache;

import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.port.out.PlaceSearchTurn;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Qué es: el reparto de turnos para usar Nominatim, como mucho uno por segundo.
 *
 * <p>Para qué sirve: si nos pasáramos del límite, nos bloquearían el servicio a todos.
 *
 * <p>Por dentro: "coger turno" es crear una clave en Redis que se borra sola al cabo de un segundo. Si ya
 * existe, alguien acaba de preguntar y toca esperar. Como está en Redis, vale también con varios
 * servidores a la vez.
 */
@Component
public class RedisPlaceSearchTurn implements PlaceSearchTurn {

    private static final String KEY = "globalest:place:turn";
    private static final Duration SLOT = Duration.ofMillis(1100); // un poco más de un segundo, por seguridad
    private static final Duration MAX_WAIT = Duration.ofSeconds(5);
    private static final Duration RETRY_EVERY = Duration.ofMillis(100);

    private final StringRedisTemplate redisTemplate;

    public RedisPlaceSearchTurn(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean await() {
        long deadline = System.nanoTime() + MAX_WAIT.toNanos();
        try {
            while (!Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(KEY, "1", SLOT))) {
                if (System.nanoTime() >= deadline) {
                    return false;
                }
                Thread.sleep(RETRY_EVERY);
            }
            return true;
        } catch (DataAccessException ex) {
            // Sin Redis no hay forma de respetar el límite: mejor no buscar.
            throw new PlaceSearchUnavailableException(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PlaceSearchUnavailableException(ex);
        }
    }
}
