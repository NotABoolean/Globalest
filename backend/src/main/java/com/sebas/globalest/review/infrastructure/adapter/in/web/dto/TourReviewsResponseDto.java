package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.review.domain.model.TourReviewsSummary;

import java.util.List;

/**
 * Qué es: el JSON con las opiniones de un tour.
 *
 * <p>Para qué sirve: junta la nota media, el total y la lista de reseñas.
 */
public record TourReviewsResponseDto(
        double averageRating,
        long totalReviews,
        List<ReviewResponseDto> reviews
) {
    public static TourReviewsResponseDto from(TourReviewsSummary summary) {
        return new TourReviewsResponseDto(
                summary.averageRating(),
                summary.totalReviews(),
                summary.reviews().stream()
                        .map(review -> review.userId() == null
                                ? ReviewResponseDto.from(review)
                                : ReviewResponseDto.from(review, summary.authors().get(review.userId())))
                        .toList()
        );
    }
}
