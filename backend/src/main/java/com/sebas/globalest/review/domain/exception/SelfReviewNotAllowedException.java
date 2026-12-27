package com.sebas.globalest.review.domain.exception;

/**
 * Qué es: el error cuando el autor de un tour intenta dejar una reseña en su propio tour.
 */
public class SelfReviewNotAllowedException extends RuntimeException {
    public SelfReviewNotAllowedException() {
        super("No puedes escribir una reseña en tu propio tour.");
    }
}
