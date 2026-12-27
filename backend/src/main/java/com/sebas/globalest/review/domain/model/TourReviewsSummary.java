package com.sebas.globalest.review.domain.model;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Qué es: el resumen de opiniones de un tour.
 *
 * <p>Para qué sirve: lleva la nota media, el total y las reseñas más recientes. El total cuenta todas,
 * no solo las de la lista. "authors" dice quién escribió cada una, por el id del usuario.
 */
public record TourReviewsSummary(
        double averageRating,
        long totalReviews,
        List<Review> reviews,
        Map<UUID, ReviewAuthor> authors
) {}
