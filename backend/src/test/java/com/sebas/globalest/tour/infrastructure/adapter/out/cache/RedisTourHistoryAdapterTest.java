package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.ViewerId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisTourHistoryAdapterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ZSetOperations<String, String> zSetOperations;

    private RedisTourHistoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new RedisTourHistoryAdapter(redisTemplate);
    }

    @Test
    @DisplayName("GuestViewer debe escribir en globalest:tour:history:guest:<uuid> con TTL de 30 días y límite de 50")
    void shouldRecordGuestHistoryWith30DayTtlAndTrimTo50() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        UUID guestId = UuidV7.generate();
        UUID tourId = UuidV7.generate();
        Instant viewedAt = Instant.ofEpochMilli(1_765_972_800_000L);
        String expectedKey = "globalest:tour:history:guest:" + guestId;

        adapter.recordView(new ViewerId.GuestViewer(guestId), tourId, viewedAt);

        verify(zSetOperations).add(expectedKey, tourId.toString(), 1_765_972_800_000.0);
        verify(zSetOperations).removeRange(expectedKey, 0, -51);
        verify(redisTemplate).expire(expectedKey, Duration.ofDays(30));
    }

    @Test
    @DisplayName("AuthenticatedViewer debe escribir en globalest:tour:history:user:<uuid> con TTL de 90 días")
    void shouldRecordAuthenticatedHistoryWith90DayTtl() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        UUID userId = UuidV7.generate();
        UUID tourId = UuidV7.generate();
        Instant viewedAt = Instant.ofEpochMilli(1_765_972_900_000L);
        String expectedKey = "globalest:tour:history:user:" + userId;

        adapter.recordView(new ViewerId.AuthenticatedViewer(userId), tourId, viewedAt);

        verify(zSetOperations).add(expectedKey, tourId.toString(), 1_765_972_900_000.0);
        verify(zSetOperations).removeRange(expectedKey, 0, -51);
        verify(redisTemplate).expire(expectedKey, Duration.ofDays(90));
    }

    @Test
    @DisplayName("recordView y getRecentTourIds deben degradar sin lanzar excepción si Redis falla")
    void shouldDegradeGracefullyOnRedisFailure() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        UUID userId = UuidV7.generate();
        UUID tourId = UuidV7.generate();
        var viewer = new ViewerId.AuthenticatedViewer(userId);
        String expectedKey = "globalest:tour:history:user:" + userId;

        when(zSetOperations.add(expectedKey, tourId.toString(), 1000.0))
                .thenThrow(new RedisConnectionFailureException("Redis down"));
        when(zSetOperations.reverseRange(expectedKey, 0, 9))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        assertThatCode(() -> adapter.recordView(viewer, tourId, Instant.ofEpochMilli(1000L)))
                .doesNotThrowAnyException();
        assertThat(adapter.getRecentTourIds(viewer, 10)).isEmpty();
    }
}
