package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class TourRedisIntegrationTest {

    @Autowired
    private TourCachePort tourCachePort;

    @Autowired
    private TourHistoryPort tourHistoryPort;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    @DisplayName("Debe cachear un Tour con TTL real en Redis y eliminarlo tras evict")
    void shouldCacheAndEvictTourInRealRedis() {
        Instant now = Instant.parse("2026-12-17T12:00:00Z");
        Tour tour = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Real Redis",
                "Prueba de caché real",
                new BigDecimal("18.50"),
                Duration.ofHours(2),
                new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790")),
                15,
                true,
                now
        );

        tourCachePort.put(tour);

        var cached = tourCachePort.getById(tour.getId());
        assertThat(cached).isPresent();
        assertThat(cached.get().getName()).isEqualTo("Tour Real Redis");
        assertThat(redisTemplate.getExpire("globalest:tour:detail:" + tour.getId(), TimeUnit.SECONDS)).isPositive();

        tourCachePort.evict(tour.getId());
        assertThat(tourCachePort.getById(tour.getId())).isEmpty();
    }

    @Test
    @DisplayName("Historial ZSET en Redis debe deduplicar por recencia y acotar a 50 entradas")
    void shouldMaintainDeduplicatedRecencyOrderAndCapAt50InRealRedis() {
        var authViewer = new ViewerId.AuthenticatedViewer(UuidV7.generate());
        UUID tourA = UuidV7.generate();
        UUID tourB = UuidV7.generate();
        UUID tourC = UuidV7.generate();

        tourHistoryPort.recordView(authViewer, tourA, Instant.ofEpochMilli(1000L));
        tourHistoryPort.recordView(authViewer, tourB, Instant.ofEpochMilli(2000L));
        tourHistoryPort.recordView(authViewer, tourC, Instant.ofEpochMilli(3000L));

        assertThat(tourHistoryPort.getRecentTourIds(authViewer, 10))
                .containsExactly(tourC, tourB, tourA);

        tourHistoryPort.recordView(authViewer, tourA, Instant.ofEpochMilli(4000L));
        assertThat(tourHistoryPort.getRecentTourIds(authViewer, 10))
                .containsExactly(tourA, tourC, tourB);

        var guestViewer = new ViewerId.GuestViewer(UuidV7.generate());
        List<UUID> recorded = new ArrayList<>();
        for (int i = 1; i <= 55; i++) {
            UUID tourId = UuidV7.generate();
            recorded.add(tourId);
            tourHistoryPort.recordView(guestViewer, tourId, Instant.ofEpochMilli(10_000L + i));
        }

        List<UUID> recent = tourHistoryPort.getRecentTourIds(guestViewer, 100);
        assertThat(recent).hasSize(50);
        assertThat(recent.getFirst()).isEqualTo(recorded.get(54));
        assertThat(recent.getLast()).isEqualTo(recorded.get(5));
        assertThat(recent).doesNotContainAnyElementsOf(recorded.subList(0, 5));
    }
}
