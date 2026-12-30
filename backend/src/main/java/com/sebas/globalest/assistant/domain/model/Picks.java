package com.sebas.globalest.assistant.domain.model;

import java.util.List;

/**
 * Qué es: lo que ha elegido la IA, sin comprobar, y los tokens gastados.
 */
public record Picks(List<TourPick> picks, int inputTokens, int outputTokens) {
}
