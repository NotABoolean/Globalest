package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.review.domain.model.Review;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponseDto(
        UUID id,
        UUID tourId,
        UUID userId,
        int rating,
        String comment,
        Instant createdAt
) {
    public static ReviewResponseDto from(Review review) {
        return new ReviewResponseDto(
                review.id(),
                review.tourId(),
                review.userId(),
                review.rating(),
                review.comment(),
                review.createdAt()
        );
    }
}
