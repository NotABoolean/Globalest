package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.review.domain.model.Review;

import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con una reseña.
 *
 * <p>Para qué sirve: es una copia de la reseña pensada para el cliente.
 */
public record ReviewResponseDto(
        UUID id,
        UUID tourId,
        UUID userId,
        int rating,
        String comment,
        Instant createdAt
) {
    public static ReviewResponseDto from(Review review) {
        return new ReviewResponseDto(
                review.id(),
                review.tourId(),
                review.userId(),
                review.rating(),
                review.comment(),
                review.createdAt()
        );
    }
}
