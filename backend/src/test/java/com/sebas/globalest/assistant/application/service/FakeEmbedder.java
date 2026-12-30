package com.sebas.globalest.assistant.application.service;

import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;
import com.sebas.globalest.assistant.domain.port.out.TextEmbedder;

import java.util.ArrayList;
import java.util.List;

/**
 * Convierte cada texto en tres números: si habla de mar, de historia y de comida. Cuenta un token por texto.
 */
class FakeEmbedder implements TextEmbedder {

    final List<List<EmbeddingInput>> calls = new ArrayList<>();

    @Override
    public Embeddings embed(List<EmbeddingInput> inputs) {
        calls.add(List.copyOf(inputs));
        return new Embeddings(inputs.stream().map(FakeEmbedder::vector).toList(), inputs.size());
    }

    private static float[] vector(EmbeddingInput input) {
        String text = switch (input) {
            case EmbeddingInput.Query(String query) -> query;
            case EmbeddingInput.Document(String title, String body) -> title + " " + body;
        };
        return new float[]{text.contains("mar") ? 1 : 0, text.contains("siglo") ? 1 : 0, text.contains("tapas") ? 1 : 0};
    }
}
