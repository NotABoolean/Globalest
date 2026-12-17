package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class TourRedisAdapter implements TourCachePort {

    private static final Logger log = LoggerFactory.getLogger(TourRedisAdapter.class);
    private static final String KEY_PREFIX = "globalest:tour:detail:";
    private static final Duration BASE_TTL = Duration.ofMinutes(15);
    private static final int MAX_JITTER_SECONDS = 120;

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;

    public TourRedisAdapter(StringRedisTemplate redisTemplate, JsonMapper jsonMapper) {
        this.redisTemplate = redisTemplate;
        this.jsonMapper = jsonMapper;
    }

    // getById, se nutre de StringRedisTemplate, JsonMapper y CachedTourSnapshot para enviar (Optional<Tour>) a -> GetTourDetailService (vía TourCachePort)
    @Override
    public Optional<Tour> getById(UUID id) {
        Objects.requireNonNull(id, "El id del tour no puede ser nulo.");
        String rawJson;
        try {
            rawJson = redisTemplate.opsForValue().get(KEY_PREFIX + id);
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            log.warn("Redis read fallback on tour cache getById for tour {}", id, ex);
            return Optional.empty();
        }

        if (rawJson == null) {
            return Optional.empty();
        }

        CachedTourSnapshot snapshot = jsonMapper.readValue(rawJson, CachedTourSnapshot.class);
        return Optional.of(snapshot.toDomain());
    }

    // put, se nutre de Tour, CachedTourSnapshot, JsonMapper y StringRedisTemplate para enviar (void) a -> TourCacheCommitListener y GetTourDetailService (vía TourCachePort)
    @Override
    public void put(Tour tour) {
        Objects.requireNonNull(tour, "El tour no puede ser nulo.");
        Duration ttl = BASE_TTL.plusSeconds(ThreadLocalRandom.current().nextInt(MAX_JITTER_SECONDS));
        String json = jsonMapper.writeValueAsString(CachedTourSnapshot.fromDomain(tour));
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + tour.getId(), json, ttl);
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            log.warn("Redis best-effort cache put failed for tour {}", tour.getId(), ex);
        }
    }

    // evict, se nutre de UUID y StringRedisTemplate para enviar (void) a -> TourCachePort (invocado en TourRedisAdapterTest y TourRedisIntegrationTest)
    @Override
    public void evict(UUID id) {
        Objects.requireNonNull(id, "El id del tour no puede ser nulo.");
        redisTemplate.delete(KEY_PREFIX + id);
    }
}
