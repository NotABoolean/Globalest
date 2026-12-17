package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

public record CreateTourCommand(
        UUID authorId,
        AuthorRole authorRole,
        String name,
        String description,
        BigDecimal price,
        Duration duration,
        GeoLocation location,
        int capacity,
        boolean promoted,
        List<String> categories,
        List<String> imageUrls
) {
    public CreateTourCommand(
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            boolean promoted
    ) {
        this(authorId, authorRole, name, description, price, duration, location, capacity, promoted, List.of(), List.of());
    }
}
