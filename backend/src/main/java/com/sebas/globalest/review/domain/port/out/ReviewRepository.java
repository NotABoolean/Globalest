package com.sebas.globalest.review.domain.port.out;

import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.ReviewAuthor;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para guardar y consultar reseñas.
 *
 * <p>Para qué sirve: el dominio no sabe que detrás hay PostgreSQL.
 *
 * <p>Por dentro: la implementa ReviewPostgresAdapter.
 */
public interface ReviewRepository {
    boolean tourExists(UUID tourId);
    Optional<UUID> findTourAuthorId(UUID tourId);
    Review save(Review review);
    List<Review> findByTourIdOrderByCreatedAtDesc(UUID tourId, int limit);
    double averageRatingByTourId(UUID tourId);
    long countByTourId(UUID tourId);
    Map<UUID, ReviewAuthor> findAuthorsByIds(Collection<UUID> userIds);
}
