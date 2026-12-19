package com.sebas.globalest.review.domain.exception;

import java.util.UUID;

/**
 * Qué es: el aviso de "ya opinaste sobre este tour".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409.
 */
public class DuplicateReviewException extends RuntimeException {
    public DuplicateReviewException(UUID tourId) {
        super("Ya has publicado una reseña para el tour " + tourId + ".");
    }
}
