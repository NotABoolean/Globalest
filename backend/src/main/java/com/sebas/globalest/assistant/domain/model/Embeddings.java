package com.sebas.globalest.assistant.domain.model;

import java.util.List;

/**
 * Qué es: los vectores de varios textos, en el mismo orden en que se pidieron, y los tokens gastados.
 */
public record Embeddings(List<float[]> vectors, int inputTokens) {
}
