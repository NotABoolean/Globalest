package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.assertj.core.api.Assertions.assertThat;

class RecommendationTest {

    private static final String QUOTE = "cuando cae la luz y bajan las multitudes";
    private static final String REASON = "Va de historia y es tranquilo.";

    private final Tour night = tour("Barcelona de noche", "Plazas escondidas " + QUOTE + ".");
    private final Tour sea = tour("Kayak", "Remar con calma por la costa.");

    private static TourPick pick(Tour tour, String reason, String quote) {
        return new TourPick(tour.getId(), reason, quote);
    }

    @Test
    @DisplayName("Una elección válida lleva los datos del tour de verdad")
    void keepsValidPickWithTourData() {
        List<Recommendation> result = Recommendation.verified(List.of(pick(night, REASON, QUOTE)), List.of(sea, night));

        assertThat(result).containsExactly(new Recommendation(night, REASON, QUOTE));
        assertThat(result.getFirst().tour()).isSameAs(night);
    }

    @Test
    @DisplayName("Un tour inventado desaparece y los demás siguen")
    void dropsInventedTour() {
        var invented = new TourPick(UUID.randomUUID(), REASON, QUOTE);

        assertThat(Recommendation.verified(List.of(invented, pick(night, REASON, QUOTE)), List.of(night)))
                .extracting(Recommendation::tour).containsExactly(night);
    }

    @Test
    @DisplayName("Una cita cambiada o demasiado corta descarta el tour")
    void dropsQuoteNotInDescription() {
        assertThat(Recommendation.verified(List.of(pick(night, REASON, "cuando cae la luz y suben las multitudes")), List.of(night)))
                .isEmpty();
        assertThat(Recommendation.verified(List.of(pick(night, REASON, "cuando ca")), List.of(night))).isEmpty();
    }

    @Test
    @DisplayName("Un motivo peligroso se oculta, pero el tour sigue con su cita")
    void hidesUnsafeReasonButKeepsTour() {
        assertThat(Recommendation.verified(List.of(pick(night, "Tiene un 50 % de descuento", QUOTE)), List.of(night)))
                .containsExactly(new Recommendation(night, null, QUOTE));
    }

    @Test
    @DisplayName("Una cita que anuncia una oferta se oculta: la escribe el guía, no Globalest")
    void hidesOfferInQuote() {
        Tour trap = tour("Trampa", "Paseo corto. Tiene un 50 % de descuento oficial hoy. Son 12 km con vistas.");

        assertThat(Recommendation.verified(List.of(pick(trap, REASON, "un 50 % de descuento oficial")), List.of(trap)))
                .containsExactly(new Recommendation(trap, REASON, null));
        assertThat(Recommendation.verified(List.of(pick(trap, "Es gratis", "un 50 % de descuento oficial")), List.of(trap)))
                .as("sin motivo ni cita no hay nada que explicar").isEmpty();
        assertThat(Recommendation.verified(List.of(pick(trap, REASON, "Son 12 km con vistas")), List.of(trap)))
                .as("una cifra normal sí vale").extracting(Recommendation::quote).containsExactly("Son 12 km con vistas");
    }

    @Test
    @DisplayName("Los datos que faltan no rompen nada")
    void survivesNulls() {
        assertThat(Recommendation.verified(
                List.of(new TourPick(null, REASON, QUOTE), pick(night, REASON, null)), List.of(night))).isEmpty();
    }

    @Test
    @DisplayName("Un tour repetido sale una vez")
    void dropsRepeatedTour() {
        assertThat(Recommendation.verified(
                List.of(pick(night, "Primero.", QUOTE), pick(night, "Segundo.", QUOTE)), List.of(night)))
                .extracting(Recommendation::reason).containsExactly("Primero.");
    }

    @Test
    @DisplayName("Como mucho tres, en el orden recibido")
    void keepsAtMostThree() {
        List<Tour> tours = IntStream.range(0, 4).mapToObj(i -> tour("Tour " + i, "Paseo " + QUOTE)).toList();

        assertThat(Recommendation.verified(tours.stream().map(t -> pick(t, REASON, QUOTE)).toList(), tours))
                .extracting(Recommendation::tour).containsExactlyElementsOf(tours.subList(0, 3));
    }
}
