package com.sebas.globalest.assistant.infrastructure.adapter.out.gemini;

import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;
import com.sebas.globalest.assistant.domain.port.out.TextEmbedder;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Qué es: convierte textos en vectores con Gemini.
 *
 * <p>Por dentro: este modelo no tiene un campo para decir si el texto pregunta o responde. Se le indica con
 * un prefijo, como pide su documentación. 768 números bastan y ocupan la cuarta parte que los 3.072 que da
 * por defecto.
 */
public class GeminiTextEmbedder implements TextEmbedder {

    private static final int DIMENSIONS = 768;
    private static final int MAX_BATCH = 100;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final GeminiClient client;
    private final String model;

    public GeminiTextEmbedder(GeminiClient client, String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public Embeddings embed(List<EmbeddingInput> inputs) {
        List<float[]> vectors = new ArrayList<>();
        int tokens = 0;
        for (int start = 0; start < inputs.size(); start += MAX_BATCH) {
            List<String> texts = inputs.subList(start, Math.min(start + MAX_BATCH, inputs.size())).stream()
                    .map(GeminiTextEmbedder::toText)
                    .toList();
            JsonNode answer = client.post(model, "batchEmbedContents",
                    Map.of("requests", texts.stream().map(this::toRequest).toList()), TIMEOUT);
            vectors.addAll(readVectors(answer, texts.size()));
            tokens += GeminiClient.tokens(
                    answer.path("usageMetadata").path("promptTokenCount"),
                    texts.stream().mapToInt(String::length).sum()
            );
        }
        return new Embeddings(vectors, tokens);
    }

    private static String toText(EmbeddingInput input) {
        return switch (input) {
            case EmbeddingInput.Query(String text) -> "task: search result | query: " + text;
            case EmbeddingInput.Document(String title, String text) -> "title: " + title + " | text: " + text;
        };
    }

    private Map<String, Object> toRequest(String text) {
        return Map.of(
                "model", "models/" + model,
                "content", Map.of("parts", List.of(Map.of("text", text))),
                "outputDimensionality", DIMENSIONS
        );
    }

    private static List<float[]> readVectors(JsonNode answer, int expected) {
        List<float[]> vectors = answer.path("embeddings").valueStream()
                .map(embedding -> toArray(embedding.path("values")))
                .toList();
        if (vectors.size() != expected) {
            throw new AssistantUnavailableException(
                    "Gemini devolvió " + vectors.size() + " vectores y se esperaban " + expected, true);
        }
        return vectors;
    }

    /**
     * Exige el tamaño pedido y números de verdad. Un vector roto que llegara a la memoria estropearía todas las
     * consultas siguientes.
     */
    private static float[] toArray(JsonNode values) {
        float[] vector = new float[values.size()];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = values.path(i).isNumber() ? (float) values.path(i).asDouble() : Float.NaN;
        }
        if (vector.length != DIMENSIONS || !allFinite(vector)) {
            throw new AssistantUnavailableException("Gemini devolvió un vector que no se puede usar", true);
        }
        return vector;
    }

    private static boolean allFinite(float[] vector) {
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                return false;
            }
        }
        return true;
    }
}
