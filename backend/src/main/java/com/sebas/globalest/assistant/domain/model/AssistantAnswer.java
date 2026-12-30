package com.sebas.globalest.assistant.domain.model;

import java.util.List;

/**
 * Qué es: la respuesta completa del asistente, con las consultas que le quedan hoy al viajero.
 */
public record AssistantAnswer(Route route, List<Recommendation> recommendations, int remainingToday) {
}
