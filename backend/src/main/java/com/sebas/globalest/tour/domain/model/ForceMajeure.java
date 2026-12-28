package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: la causa mayor que alega quien cancela con menos de 7 días.
 *
 * <p>Para qué sirve: deja escrito el motivo. Nadie lo comprueba.
 *
 * <p>Por dentro: la nota es interna y no se enseña a los viajeros, porque puede contener datos de salud. Solo es
 * obligatoria con OTHER, que por sí solo no explica nada.
 */
public record ForceMajeure(CancellationCategory category, String note) {

    public static final int MAX_NOTE_LENGTH = 500;

    public ForceMajeure {
        if (category == null) {
            throw new IllegalArgumentException("Elige el motivo de la cancelación.");
        }
        note = note == null || note.isBlank() ? null : note.strip();
        if (note == null && category == CancellationCategory.OTHER) {
            throw new IllegalArgumentException("Explica el motivo de la cancelación.");
        }
        if (note != null && note.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("La explicación no puede superar los 500 caracteres.");
        }
    }
}
