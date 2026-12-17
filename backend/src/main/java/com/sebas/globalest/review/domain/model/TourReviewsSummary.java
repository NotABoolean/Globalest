package com.sebas.globalest.review.domain.model;

import java.util.List;

public record TourReviewsSummary(
        double averageRating,
        long totalReviews,
        List<Review> reviews
) {}
