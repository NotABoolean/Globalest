package com.sebas.globalest.review.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: una reseña: una nota del 1 al 5 y, si se quiere, un comentario.
 *
 * <p>Para qué sirve: garantiza que la nota es válida y que el comentario no pasa de 1000 caracteres.
 * Un comentario en blanco se guarda como null. userId es null si su autor ha eliminado la cuenta.
 */
public record Review(
        UUID id,
        UUID tourId,
        UUID userId,
        int rating,
        String comment,
        Instant createdAt
) {
    public static final int MAX_COMMENT_LENGTH = 1000;

    public Review {
        if (id == null || tourId == null || createdAt == null) {
            throw new IllegalArgumentException("Los campos obligatorios de la reseña no pueden ser nulos.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("La puntuación debe estar entre 1 y 5.");
        }
        if (comment == null || comment.isBlank()) {
            comment = null;
        } else {
            comment = comment.strip();
            if (comment.length() > MAX_COMMENT_LENGTH) {
                throw new IllegalArgumentException("El comentario no puede superar los 1000 caracteres.");
            }
        }
    }

    public static Review create(UUID tourId, UUID userId, int rating, String comment, Instant now) {
        if (userId == null) {
            throw new IllegalArgumentException("Una reseña nueva necesita autor.");
        }
        return new Review(UuidV7.generate(), tourId, userId, rating, comment, now);
    }
}
