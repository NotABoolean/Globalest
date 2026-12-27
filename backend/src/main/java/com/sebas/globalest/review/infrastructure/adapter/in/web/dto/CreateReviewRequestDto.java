package com.sebas.globalest.review.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Qué es: el JSON que envía el cliente para opinar.
 *
 * <p>Para qué sirve: lleva la nota y un comentario opcional.
 */
public record CreateReviewRequestDto(
        @Min(value = 1, message = "La puntuación mínima es 1.")
        @Max(value = 5, message = "La puntuación máxima es 5.")
        int rating,

        @Size(max = 1000, message = "El comentario no puede superar los 1000 caracteres.")
        String comment
) {}
