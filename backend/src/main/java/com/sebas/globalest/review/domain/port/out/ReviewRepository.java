package com.sebas.globalest.review.domain.port.out;

import com.sebas.globalest.review.domain.model.Review;

import java.util.List;
import java.util.UUID;

public interface ReviewRepository {
    boolean tourExists(UUID tourId);
    Review save(Review review);
    List<Review> findByTourIdOrderByCreatedAtDesc(UUID tourId, int limit);
    double averageRatingByTourId(UUID tourId);
    long countByTourId(UUID tourId);
}
