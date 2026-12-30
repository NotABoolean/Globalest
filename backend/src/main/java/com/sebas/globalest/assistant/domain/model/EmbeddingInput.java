package com.sebas.globalest.assistant.domain.model;

/**
 * Qué es: un texto que se va a convertir en vector.
 *
 * <p>Para qué sirve: los modelos aciertan más si saben si el texto pregunta (Query) o responde (Document).
 */
public sealed interface EmbeddingInput {

    record Query(String text) implements EmbeddingInput {
    }

    record Document(String title, String text) implements EmbeddingInput {
    }
}
