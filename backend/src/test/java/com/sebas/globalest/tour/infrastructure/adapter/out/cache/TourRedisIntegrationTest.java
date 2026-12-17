package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class TourRedisIntegrationTest {

    @Autowired
    private TourHistoryPort tourHistoryPort;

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
