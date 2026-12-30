package com.sebas.globalest.assistant.infrastructure.adapter.out.gemini;

import com.sebas.globalest.assistant.LiveKey;
import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;
import com.sebas.globalest.assistant.domain.model.Picks;
import com.sebas.globalest.assistant.domain.model.TourPick;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Llama a Google de verdad para comprobar que el formato es el que esperamos. Gasta cuota: solo se ejecuta
 * con ASSISTANT_LIVE=true.
 */
@EnabledIfEnvironmentVariable(named = "ASSISTANT_LIVE", matches = "true")
class GeminiLiveTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final GeminiClient client = new GeminiClient(GeminiClient.DEFAULT_URL, LiveKey.read(), json);

    @Test
    @DisplayName("Google devuelve un vector de 768 números por texto")
    void embedsForReal() {
        Embeddings result = new GeminiTextEmbedder(client, "gemini-embedding-2").embed(List.of(
                new EmbeddingInput.Query("algo tranquilo"), new EmbeddingInput.Document("Kayak", "Remar en calma.")));

        assertThat(result.vectors()).hasSize(2).allSatisfy(vector -> assertThat(vector).hasSize(768));
        assertThat(result.inputTokens()).isPositive();
    }

    @Test
    @DisplayName("Google elige el tour que encaja y copia una cita real")
    void picksForReal() {
        Tour sea = tour("Kayak al amanecer", "Remar por el mar en calma, antes de que llegue la gente.");
        Tour party = tour("Ruta de discotecas", "Música a todo volumen hasta la madrugada.");

        Picks result = new GeminiTourPicker(client, json, "gemini-3.5-flash-lite")
                .pick(TravelerWish.of("algo tranquilo junto al mar", "es"), List.of(party, sea));

        assertThat(result.picks()).extracting(TourPick::tourId).containsExactly(sea.getId());
        assertThat(sea.getDescription()).contains(result.picks().getFirst().quote());
        assertThat(result.inputTokens()).isPositive();
        assertThat(result.outputTokens()).isPositive();
    }
}
