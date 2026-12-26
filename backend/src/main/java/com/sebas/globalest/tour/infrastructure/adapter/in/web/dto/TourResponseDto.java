package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con los datos de un tour.
 *
 * <p>Para qué sirve: decide qué se enseña y con qué forma, sin atar la API a la tabla ni al dominio.
 */
public record TourResponseDto(
        UUID id,
        UUID authorId,
        String authorUsername,
        String authorPhoto,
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
        List<TourStopResponseDto> stops,
        Instant createdAt,
        Instant updatedAt
) {
    // from, se nutre de Tour para enviar (TourResponseDto) a -> TourController y NearbyTourResponseDto
    public static TourResponseDto from(Tour tour) {
        return from(tour, null);
    }

    public static TourResponseDto from(Tour tour, TourAuthor author) {
        return new TourResponseDto(
                tour.getId(),
                tour.getAuthorId(),
                author == null ? null : author.username(),
                author == null ? null : author.photo(),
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
                TourStopResponseDto.fromAll(tour.getStops()),
                tour.getCreatedAt(),
                tour.getUpdatedAt()
        );
    }
}
