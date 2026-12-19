package com.sebas.globalest.review.domain.model;

import java.util.List;

/**
 * Qué es: el resumen de opiniones de un tour.
 *
 * <p>Para qué sirve: lleva la nota media, el total y las reseñas más recientes. El total cuenta todas,
 * no solo las de la lista.
 */
public record TourReviewsSummary(
        double averageRating,
        long totalReviews,
        List<Review> reviews
) {}
