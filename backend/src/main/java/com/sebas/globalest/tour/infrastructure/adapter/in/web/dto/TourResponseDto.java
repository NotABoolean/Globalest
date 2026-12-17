package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.Tour;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TourResponseDto(
        UUID id,
        UUID authorId,
        AuthorRole authorRole,
        String name,
        String description,
        BigDecimal price,
        long durationMinutes,
        BigDecimal latitude,
        BigDecimal longitude,
        int capacity,
        boolean promoted,
        List<String> categories,
        List<String> imageUrls,
        Instant createdAt,
        Instant updatedAt
) {
    // from, se nutre de Tour para enviar (TourResponseDto) a -> TourController y NearbyTourResponseDto
    public static TourResponseDto from(Tour tour) {
        return new TourResponseDto(
                tour.getId(),
                tour.getAuthorId(),
                tour.getAuthorRole(),
                tour.getName(),
                tour.getDescription(),
                tour.getPrice(),
                tour.getDuration().toMinutes(),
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
}
