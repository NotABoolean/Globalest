package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.infrastructure.cache.CacheRedisClient;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Qué es: el historial de tours vistos, guardado en Redis.
 *
 * <p>Para qué sirve: recuerda los últimos 50 tours de cada persona.
 *
 * <p>Por dentro: usa una lista ordenada de Redis (ZSET) donde la nota de cada tour es la hora de la
 * visita. Si vuelves a ver un tour no se repite: solo sube al principio. Caduca a los 90 días, o a los
 * 30 si es un invitado.
 */
@Component
public class RedisTourHistoryAdapter implements TourHistoryPort {

    private static final Logger log = LoggerFactory.getLogger(RedisTourHistoryAdapter.class);
    private static final String USER_KEY_PREFIX = "globalest:tour:history:user:";
    private static final String GUEST_KEY_PREFIX = "globalest:tour:history:guest:";
    private static final Duration USER_TTL = Duration.ofDays(90);
    private static final Duration GUEST_TTL = Duration.ofDays(30);
    private static final int MAX_HISTORY_ENTRIES = 50;

    private final StringRedisTemplate redisTemplate;

    public RedisTourHistoryAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Autowired
    public RedisTourHistoryAdapter(CacheRedisClient cacheRedisClient) {
        this(cacheRedisClient.template());
    }

    // recordView, se nutre de ViewerId, Instant y StringRedisTemplate para enviar (void) a -> GetTourDetailService (vía TourHistoryPort)
    @Override
    public void recordView(ViewerId viewer, UUID tourId, Instant viewedAt) {
        Objects.requireNonNull(viewer, "El identificador del visitante no puede ser nulo.");
        Objects.requireNonNull(tourId, "El identificador del tour no puede ser nulo.");
        Objects.requireNonNull(viewedAt, "La fecha de visualización no puede ser nula.");

        try {
            String key = keyFor(viewer);
            redisTemplate.opsForZSet().add(key, tourId.toString(), (double) viewedAt.toEpochMilli());
            // Borra los más antiguos y deja solo los 50 últimos.
            redisTemplate.opsForZSet().removeRange(key, 0, -(MAX_HISTORY_ENTRIES + 1));
            redisTemplate.expire(key, ttlFor(viewer));
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            // El historial es un extra. Si Redis falla se anota en el log, pero el usuario ve su tour
            // igualmente.
            log.warn("Redis unavailable while recording tour view for viewer {} and tour {}", viewer.id(), tourId, ex);
        }
    }

    // getRecentTourIds, se nutre de ViewerId y StringRedisTemplate para enviar (List<UUID>) a -> GetTourHistoryService (vía TourHistoryPort)
    @Override
    public List<UUID> getRecentTourIds(ViewerId viewer, int limit) {
        Objects.requireNonNull(viewer, "El identificador del visitante no puede ser nulo.");
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite del historial debe ser mayor que cero.");
        }

        int cappedLimit = Math.min(limit, MAX_HISTORY_ENTRIES);
        try {
            Set<String> ids = redisTemplate.opsForZSet().reverseRange(keyFor(viewer), 0, cappedLimit - 1);
            if (ids == null || ids.isEmpty()) {
                return List.of();
            }
            return ids.stream().map(UUID::fromString).toList();
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            log.warn("Redis unavailable while reading tour history for viewer {}", viewer.id(), ex);
            return List.of();
        }
    }

    // forget, se nutre de ViewerId y StringRedisTemplate para enviar (void) a -> DeleteAuthorToursService (vía TourHistoryPort)
    @Override
    public void forget(ViewerId viewer) {
        Objects.requireNonNull(viewer, "El identificador del visitante no puede ser nulo.");
        try {
            redisTemplate.delete(keyFor(viewer));
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            // No impide eliminar la cuenta: el historial caduca solo.
            log.warn("Redis unavailable while forgetting tour history for viewer {}", viewer.id(), ex);
        }
    }

    // keyFor, se nutre de ViewerId para enviar (String) a -> RedisTourHistoryAdapter
    private String keyFor(ViewerId viewer) {
        return switch (viewer) {
            case ViewerId.AuthenticatedViewer(var id) -> USER_KEY_PREFIX + id;
            case ViewerId.GuestViewer(var id) -> GUEST_KEY_PREFIX + id;
        };
    }

    // ttlFor, se nutre de ViewerId para enviar (Duration) a -> RedisTourHistoryAdapter
    private Duration ttlFor(ViewerId viewer) {
        return switch (viewer) {
            case ViewerId.AuthenticatedViewer _ -> USER_TTL;
            case ViewerId.GuestViewer _ -> GUEST_TTL;
        };
    }
}
