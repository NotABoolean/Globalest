package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.review.domain.model.TourReviewsSummary;

import java.util.List;

public record TourReviewsResponseDto(
        double averageRating,
        long totalReviews,
        List<ReviewResponseDto> reviews
) {
    public static TourReviewsResponseDto from(TourReviewsSummary summary) {
        return new TourReviewsResponseDto(
                summary.averageRating(),
                summary.totalReviews(),
                summary.reviews().stream().map(ReviewResponseDto::from).toList()
        );
    }
}
