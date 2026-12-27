package com.sebas.globalest.review.domain.port.in;

import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.TourReviewsSummary;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para publicar y leer reseñas.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa ReviewService.
 */
public interface ReviewUseCase {
    Review create(UUID tourId, UUID userId, int rating, String comment);
    TourReviewsSummary listByTour(UUID tourId, int limit);
}
