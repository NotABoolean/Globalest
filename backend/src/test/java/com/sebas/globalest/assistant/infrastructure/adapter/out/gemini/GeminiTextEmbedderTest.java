package com.sebas.globalest.assistant.infrastructure.adapter.out.gemini;

import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.List;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiTextEmbedderTest {

    private FakeGemini gemini;
    private GeminiTextEmbedder embedder;

    @BeforeEach
    void start() throws IOException {
        gemini = new FakeGemini();
        gemini.answer = GeminiTextEmbedderTest::lengthAsVector;
        embedder = new GeminiTextEmbedder(gemini.client(), "gemini-embedding-2");
    }

    @AfterEach
    void stop() {
        gemini.close();
    }

    /** El vector de cada texto es su longitud: así se ve si se ha cambiado el orden. */
    private static String lengthAsVector(JsonNode body) {
        return "{\"embeddings\":[" + body.path("requests").valueStream()
                .map(request -> vector(textOf(request).length()))
                .collect(joining(",")) + "],\"usageMetadata\":{\"promptTokenCount\":7}}";
    }

    /** 768 números: el primero es el dado y los demás, cero. */
    private static String vector(Object first) {
        return "{\"values\":[" + first + ",0".repeat(767) + "]}";
    }

    private static String textOf(JsonNode request) {
        return request.path("content").path("parts").path(0).path("text").asString();
    }

    @Test
    @DisplayName("Dice qué texto pregunta y cuál responde; la clave va en la cabecera")
    void sendsPrefixesAndKeyHeader() {
        embedder.embed(List.of(new EmbeddingInput.Query("mar en calma"), new EmbeddingInput.Document("Kayak", "Remar.")));

        var request = gemini.requests.getFirst();
        assertThat(request.path()).isEqualTo("/models/gemini-embedding-2:batchEmbedContents");
        assertThat(request.key()).isEqualTo("clave-secreta");
        assertThat(request.body().path("requests").valueStream().map(GeminiTextEmbedderTest::textOf))
                .containsExactly("task: search result | query: mar en calma", "title: Kayak | text: Remar.");
        assertThat(request.body().path("requests").path(0).path("model").asString()).isEqualTo("models/gemini-embedding-2");
        assertThat(request.body().path("requests").path(0).path("outputDimensionality").asInt()).isEqualTo(768);
    }

    @Test
    @DisplayName("Los vectores vuelven en el orden pedido, con sus tokens")
    void keepsOrderAndCountsTokens() {
        Embeddings result = embedder.embed(List.of(new EmbeddingInput.Document("A", "largo largo"), new EmbeddingInput.Document("A", "x")));

        assertThat(result.vectors()).extracting(vector -> vector[0]).containsExactly(28f, 18f);
        assertThat(result.inputTokens()).isEqualTo(7);
    }

    @Test
    @DisplayName("Si Google no dice los tokens, se estiman: uno por cada cuatro caracteres")
    void estimatesTokens() {
        gemini.answer = _ -> "{\"embeddings\":[" + vector(1) + "]}";

        assertThat(embedder.embed(List.of(new EmbeddingInput.Document("A", "x"))).inputTokens()).isEqualTo(5);
    }

    @Test
    @DisplayName("Más de cien textos van en varias llamadas")
    void splitsBigBatches() {
        List<EmbeddingInput> inputs = IntStream.range(0, 101)
                .<EmbeddingInput>mapToObj(i -> new EmbeddingInput.Document("A", "x".repeat(i + 1))).toList();

        Embeddings result = embedder.embed(inputs);

        assertThat(gemini.requests).hasSize(2);
        assertThat(result.vectors()).hasSize(101);
        assertThat(result.vectors().getLast()[0]).isEqualTo(118f);
        assertThat(result.inputTokens()).isEqualTo(14);
    }

    @Test
    @DisplayName("Un vector de menos o vacío es un fallo: no se sabe de quién es cada uno")
    void failsWhenCountDiffers() {
        List<EmbeddingInput> two = List.of(new EmbeddingInput.Query("mar"), new EmbeddingInput.Query("sol"));

        gemini.answer = _ -> "{\"embeddings\":[" + vector(1) + "]}";
        assertThatThrownBy(() -> embedder.embed(two)).isInstanceOf(AssistantUnavailableException.class);
        gemini.answer = _ -> "{\"embeddings\":[" + vector(1) + ",{\"values\":[]}]}";
        assertThatThrownBy(() -> embedder.embed(two)).isInstanceOf(AssistantUnavailableException.class);
    }

    @Test
    @DisplayName("Un vector corto o con algo que no es un número es un fallo, y no se queda en memoria")
    void failsWithBrokenVectors() {
        List<EmbeddingInput> one = List.of(new EmbeddingInput.Query("mar"));

        for (String broken : List.of("{\"values\":[1,2]}", vector("\"hola\""), vector("null"), vector("1e999"))) {
            gemini.answer = _ -> "{\"embeddings\":[" + broken + "]}";
            assertThatThrownBy(() -> embedder.embed(one)).isInstanceOf(AssistantUnavailableException.class);
        }
    }
}
