package com.sebas.globalest.assistant.application.service;

import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.assertj.core.api.Assertions.assertThat;

class TourRankingTest {

    private final FakeEmbedder embedder = new FakeEmbedder();
    private final TourRanking ranking = new TourRanking(embedder);

    private final Tour food = tour("Bares", "Ruta de tapas por el barrio.");
    private final Tour sea = tour("Kayak", "Remar por el mar.");
    private final Tour both = tour("Puerto", "Ver el mar y comer tapas.");

    @Test
    @DisplayName("Los más parecidos van primero y se respeta el límite")
    void sortsBySimilarityAndLimits() {
        var result = ranking.closest("quiero ver el mar", List.of(food, both, sea), 2);

        assertThat(result.tours()).extracting(TourRanking.Scored::tour).containsExactly(sea, both);
        assertThat(result.tours().getFirst().similarity()).isGreaterThan(0.99);
        assertThat(result.inputTokens()).isEqualTo(4);
    }

    @Test
    @DisplayName("Cada tour se calcula una vez; después solo se envía la frase")
    void embedsEachTourOnce() {
        ranking.closest("mar", List.of(food, sea), 2);
        ranking.closest("tapas", List.of(food, sea), 2);

        assertThat(embedder.calls).hasSize(2);
        assertThat(embedder.calls.get(1)).containsExactly(new EmbeddingInput.Query("tapas"));
    }

    @Test
    @DisplayName("Si el guía cambia la descripción, se calcula otra vez solo ese tour")
    void embedsAgainWhenDescriptionChanges() {
        ranking.closest("mar", List.of(food, sea), 2);
        Tour edited = tour(food.getId(), "Bares", "Ahora vamos al mar.");

        var result = ranking.closest("mar", List.of(edited, sea), 2);

        assertThat(embedder.calls.get(1)).hasSize(2);
        assertThat(result.tours()).extracting(TourRanking.Scored::similarity).allMatch(value -> value > 0.99);
    }

    @Test
    @DisplayName("Un tour retirado no sale y no se queda en memoria")
    void forgetsWithdrawnTours() {
        ranking.closest("mar", List.of(food, sea), 2);
        assertThat(ranking.closest("mar", List.of(food), 2).tours())
                .extracting(TourRanking.Scored::tour).containsExactly(food);

        ranking.closest("mar", List.of(food, sea), 2);

        assertThat(embedder.calls.get(2)).as("la frase y el tour que vuelve").hasSize(2);
    }

    @Test
    @DisplayName("Dos tours con el mismo texto se calculan una vez y salen los dos")
    void handlesIdenticalTexts() {
        Tour copy = tour("Kayak", "Remar por el mar.");

        assertThat(ranking.closest("mar", List.of(sea, copy), 5).tours()).hasSize(2);
        assertThat(embedder.calls.getFirst()).hasSize(2);
    }
}
