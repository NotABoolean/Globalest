package com.sebas.globalest.assistant.domain.model;

/**
 * Qué es: lo que gastó una consulta.
 *
 * <p>Para qué sirve: con los tokens se calcula el coste. No lleva la frase: eso no se guarda.
 */
public record UsageReport(Route route, UsageOutcome outcome, int embeddingTokens, int inputTokens, int outputTokens) {
}
