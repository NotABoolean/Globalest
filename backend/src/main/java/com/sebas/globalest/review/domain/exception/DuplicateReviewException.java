package com.sebas.globalest.review.domain.exception;

import java.util.UUID;

public class DuplicateReviewException extends RuntimeException {
    public DuplicateReviewException(UUID tourId) {
        super("Ya has publicado una reseña para el tour " + tourId + ".");
    }
}
