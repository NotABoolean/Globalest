package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.ReviewAuthor;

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
        String authorUsername,
        String authorPhoto,
        int rating,
        String comment,
        Instant createdAt
) {
    public static ReviewResponseDto from(Review review) {
        return from(review, null);
    }

    public static ReviewResponseDto from(Review review, ReviewAuthor author) {
        return new ReviewResponseDto(
                review.id(),
                review.tourId(),
                review.userId(),
                author == null ? null : author.username(),
                author == null ? null : author.photo(),
                review.rating(),
                review.comment(),
                review.createdAt()
        );
    }
}
