package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import jakarta.validation.constraints.Size;

/**
 * Qué es: el JSON con la causa mayor de una cancelación.
 *
 * <p>Para qué sirve: solo hace falta con menos de 7 días, así que todo él es opcional. Sin categoría se entiende
 * que no se alega nada.
 */
public record ForceMajeureRequestDto(
        CancellationCategory category,

        @Size(max = ForceMajeure.MAX_NOTE_LENGTH, message = "La explicación no puede superar los 500 caracteres.")
        String note
) {
    /** La causa mayor alegada, o null si no llegó ninguna. */
    public static ForceMajeure toDomain(ForceMajeureRequestDto request) {
        return request == null || request.category() == null ? null : new ForceMajeure(request.category(), request.note());
    }
}
