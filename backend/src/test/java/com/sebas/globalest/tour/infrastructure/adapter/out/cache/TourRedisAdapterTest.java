package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TourRedisAdapterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private TourRedisAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new TourRedisAdapter(redisTemplate, JsonMapper.builder().build());
    }

    @Test
    @DisplayName("put + getById debe conservar todos los campos de Tour y fijar TTL con jitter en [15m, 17m)")
    void shouldRoundTripTourAndSetJitteredTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        Tour tour = sampleTour();
        String expectedKey = "globalest:tour:detail:" + tour.getId();

        adapter.put(tour);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        verify(valueOperations).set(eq(expectedKey), jsonCaptor.capture(), ttlCaptor.capture());

        Duration ttl = ttlCaptor.getValue();
        assertThat(ttl).isGreaterThanOrEqualTo(Duration.ofMinutes(15));
        assertThat(ttl).isLessThan(Duration.ofMinutes(17));

        when(valueOperations.get(expectedKey)).thenReturn(jsonCaptor.getValue());

        Optional<Tour> loaded = adapter.getById(tour.getId());
        assertThat(loaded).isPresent();
        Tour cached = loaded.get();
        assertThat(cached.getId()).isEqualTo(tour.getId());
        assertThat(cached.getAuthorId()).isEqualTo(tour.getAuthorId());
        assertThat(cached.getAuthorRole()).isEqualTo(AuthorRole.COMPANY);
        assertThat(cached.getName()).isEqualTo(tour.getName());
        assertThat(cached.getDescription()).isEqualTo(tour.getDescription());
        assertThat(cached.getPrice()).isEqualByComparingTo(tour.getPrice());
        assertThat(cached.getDuration()).isEqualTo(tour.getDuration());
        assertThat(cached.getLocation()).isEqualTo(tour.getLocation());
        assertThat(cached.getCapacity()).isEqualTo(tour.getCapacity());
        assertThat(cached.isPromoted()).isTrue();
    }

    @Test
    @DisplayName("getById debe devolver Optional.empty() en cache miss")
    void shouldReturnEmptyOnCacheMiss() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID id = UuidV7.generate();
        when(valueOperations.get("globalest:tour:detail:" + id)).thenReturn(null);

        assertThat(adapter.getById(id)).isEmpty();
    }

    @Test
    @DisplayName("getById debe degradar a Optional.empty() si Redis falla, pero propagar JacksonException si el JSON está corrupto")
    void shouldFallbackOnRedisConnectionFailureButPropagateCorruptJson() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID id = UuidV7.generate();
        String key = "globalest:tour:detail:" + id;

        when(valueOperations.get(key)).thenThrow(new RedisConnectionFailureException("Redis down"));
        assertThat(adapter.getById(id)).isEmpty();

        doReturn("{corrupt-json").when(valueOperations).get(key);
        assertThatThrownBy(() -> adapter.getById(id))
                .isInstanceOf(JacksonException.class);
    }

    @Test
    @DisplayName("evict debe eliminar la clave y propagar RedisConnectionFailureException sin ocultarla")
    void shouldEvictKeyAndPropagateRedisFailure() {
        UUID id = UuidV7.generate();
        String key = "globalest:tour:detail:" + id;

        adapter.evict(id);
        verify(redisTemplate).delete(key);

        when(redisTemplate.delete(key)).thenThrow(new RedisConnectionFailureException("Redis down"));
        assertThatThrownBy(() -> adapter.evict(id))
                .isInstanceOf(RedisConnectionFailureException.class);
    }

    private Tour sampleTour() {
        Instant now = Instant.parse("2026-12-17T12:00:00Z");
        return new Tour(
                UuidV7.generate(),
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Catedral de Toledo",
                "Recorrido completo con entradas",
                new BigDecimal("29.95"),
                Duration.ofMinutes(135),
                new GeoLocation(new BigDecimal("39.856777"), new BigDecimal("-4.024476")),
                16,
                true,
                now,
                now
        );
    }
}
