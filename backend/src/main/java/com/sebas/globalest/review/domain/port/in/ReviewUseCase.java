package com.sebas.globalest.review.domain.port.in;

import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.TourReviewsSummary;

import java.util.UUID;

public interface ReviewUseCase {
    Review create(UUID tourId, UUID userId, int rating, String comment);
    TourReviewsSummary listByTour(UUID tourId, int limit);
}
