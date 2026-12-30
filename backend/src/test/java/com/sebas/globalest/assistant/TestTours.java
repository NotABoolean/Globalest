package com.sebas.globalest.assistant;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Tours de verdad para las pruebas del asistente.
 */
public final class TestTours {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    private TestTours() {
    }

    public static Tour tour(String name, String description) {
        return tour(UUID.randomUUID(), name, description);
    }

    public static Tour tour(UUID id, String name, String description) {
        return new Tour(
                id, UUID.randomUUID(), AuthorRole.COMPANY, name, description, new BigDecimal("18.00"),
                Duration.ofMinutes(120), new GeoLocation(new BigDecimal("41.38"), new BigDecimal("2.17")), 10, false,
                List.of("historia"), List.of(), List.of(), NOW, NOW
        );
    }
}
