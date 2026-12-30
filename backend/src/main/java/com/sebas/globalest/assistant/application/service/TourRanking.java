package com.sebas.globalest.assistant.application.service;

import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;
import com.sebas.globalest.assistant.domain.model.Vectors;
import com.sebas.globalest.assistant.domain.port.out.TextEmbedder;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourStop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Qué es: la parte de búsqueda del RAG. Encuentra los tours que más se parecen a una frase.
 *
 * <p>Para qué sirve: compara significados, no palabras. Así «sin multitudes» encuentra «al amanecer, antes
 * de que llegue la gente».
 *
 * <p>Por dentro: los vectores de los tours se guardan en memoria y la llave es su propio texto. Si el guía
 * lo cambia, la llave cambia y se calcula otra vez. Vale para cientos de tours, no para miles.
 */
public class TourRanking {

    public record Scored(Tour tour, double similarity) {
    }

    public record Ranking(List<Scored> tours, int inputTokens) {
    }

    private final TextEmbedder embedder;
    private final Map<EmbeddingInput.Document, float[]> memory = new ConcurrentHashMap<>();

    public TourRanking(TextEmbedder embedder) {
        this.embedder = embedder;
    }

    public Ranking closest(String text, List<Tour> tours, int limit) {
        Map<Tour, EmbeddingInput.Document> documents = tours.stream()
                .collect(Collectors.toMap(tour -> tour, TourRanking::toDocument, (first, _) -> first));
        Set<EmbeddingInput.Document> current = Set.copyOf(documents.values());
        memory.keySet().retainAll(current);

        // Copia propia: otra consulta puede vaciar la memoria mientras esta espera a la IA.
        Map<EmbeddingInput.Document, float[]> vectors = new HashMap<>(memory);
        List<EmbeddingInput.Document> missing = current.stream().filter(doc -> !vectors.containsKey(doc)).toList();

        List<EmbeddingInput> request = new ArrayList<>();
        request.add(new EmbeddingInput.Query(text));
        request.addAll(missing);
        Embeddings answer = embedder.embed(request);
        for (int i = 0; i < missing.size(); i++) {
            vectors.put(missing.get(i), answer.vectors().get(i + 1));
            memory.put(missing.get(i), answer.vectors().get(i + 1));
        }

        float[] query = answer.vectors().getFirst();
        List<Scored> scored = tours.stream()
                .map(tour -> new Scored(tour, Vectors.similarity(query, vectors.get(documents.get(tour)))))
                .sorted(Comparator.comparingDouble(Scored::similarity).reversed())
                .limit(limit)
                .toList();
        return new Ranking(scored, answer.inputTokens());
    }

    private static EmbeddingInput.Document toDocument(Tour tour) {
        String text = Stream.of(
                        Stream.of(tour.getDescription()),
                        tour.getCategories().stream(),
                        tour.getStops().stream().map(TourRanking::describe)
                )
                .flatMap(part -> part)
                .collect(Collectors.joining("\n"));
        return new EmbeddingInput.Document(tour.getName(), text);
    }

    private static String describe(TourStop stop) {
        return stop.description() == null ? stop.name() : stop.name() + ": " + stop.description();
    }
}
