package com.sebas.globalest.assistant.domain.model;

import java.util.UUID;

/**
 * Qué es: un tour elegido por la IA, tal como lo dice ella.
 *
 * <p>Para qué sirve: separa lo que afirma la IA de lo comprobado. Nada de aquí se enseña sin pasar antes
 * por {@link Recommendation#verified}.
 */
public record TourPick(UUID tourId, String reason, String quote) {
}
