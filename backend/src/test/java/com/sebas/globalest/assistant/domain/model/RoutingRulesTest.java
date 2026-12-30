package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.assertj.core.api.Assertions.assertThat;

class RoutingRulesTest {

    private static TravelerWish wish(String text) {
        return TravelerWish.of(text, "es");
    }

    @ParameterizedTest
    @CsvSource({
            "tours en Barcelona, barcelona",
            "ruta de tapas, tapas",
            "Food tour in Madrid, food madrid",
            "¿Flamenco?, flamenco",
            "Visita a Málaga, malaga"
    })
    @DisplayName("Una búsqueda simple se queda en sus palabras con significado")
    void acceptsSimpleSearches(String text, String terms) {
        assertThat(RoutingRules.searchTerms(wish(text))).contains(terms);
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin multitudes", "nada de museos", "sense soroll", "without crowds", "senza folla", "ohne Touristen", "I don't like museums", "dont like museums",
            "evitando multitudes", "apenas gente", "tampoco playa", "nessun museo", "keiner Museen"})
    @DisplayName("Una negación nunca es simple: el buscador daría justo lo contrario")
    void rejectsNegations(String text) {
        assertThat(RoutingRules.searchTerms(wish(text))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"algo tranquilo, con historia y sin multitudes", "un paseo bonito romántico nocturno barato", "un tour", "2 horas"})
    @DisplayName("No es simple una frase larga, vacía de significado o con cifras")
    void rejectsOtherWishes(String text) {
        assertThat(RoutingRules.searchTerms(wish(text))).isEmpty();
    }

    @Test
    @DisplayName("El buscador encuentra «mar» dentro de «Marrakech»: aquí solo valen palabras enteras")
    void matchesWholeWordsOnly() {
        Tour marrakech = tour("Zocos de Marrakech", "Paseo por la medina con té.");
        Tour coast = tour("Kayak", "Remar por el mar en calma.");

        assertThat(RoutingRules.mentions(marrakech, "mar")).isFalse();
        assertThat(RoutingRules.mentions(coast, "mar")).isTrue();
        assertThat(RoutingRules.mentions(coast, "mar kayak")).isTrue();
        assertThat(RoutingRules.mentions(coast, "historia")).as("categoría").isTrue();
    }
}
