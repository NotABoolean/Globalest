package com.sebas.globalest.tour.infrastructure.adapter.out.cache;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record CachedTourSnapshot(
        UUID id,
        UUID authorId,
        AuthorRole authorRole,
        String name,
        String description,
        BigDecimal price,
        long durationSeconds,
        BigDecimal latitude,
        BigDecimal longitude,
        int capacity,
        boolean promoted,
        List<String> categories,
        List<String> imageUrls,
        Instant createdAt,
        Instant updatedAt
) {
    // fromDomain, se nutre de Tour para enviar (CachedTourSnapshot) a -> TourRedisAdapter
    static CachedTourSnapshot fromDomain(Tour tour) {
        return new CachedTourSnapshot(
                tour.getId(),
                tour.getAuthorId(),
                tour.getAuthorRole(),
                tour.getName(),
                tour.getDescription(),
                tour.getPrice(),
                tour.getDuration().toSeconds(),
                tour.getLocation().latitude(),
                tour.getLocation().longitude(),
                tour.getCapacity(),
                tour.isPromoted(),
                tour.getCategories(),
                tour.getImageUrls(),
                tour.getCreatedAt(),
                tour.getUpdatedAt()
        );
    }

    // toDomain, se nutre de CachedTourSnapshot, Duration y GeoLocation para enviar (Tour) a -> TourRedisAdapter
    Tour toDomain() {
        return new Tour(
                id,
                authorId,
                authorRole,
                name,
                description,
                price,
                Duration.ofSeconds(durationSeconds),
                new GeoLocation(latitude, longitude),
                capacity,
                promoted,
                categories == null ? List.of() : categories,
                imageUrls == null ? List.of() : imageUrls,
                createdAt,
                updatedAt
        );
    }
}
