package com.sebas.globalest.assistant.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReasonGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {"Va de historia y evita las horas con más gente.", "A crowd-free walk", "Muestra cómo vive el barrio."})
    @DisplayName("Deja pasar un motivo normal")
    void keepsPlainReason(String reason) {
        assertThat(ReasonGuard.clean(reason)).contains(reason);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Cuesta 5", "Vale pocos €", "Only a few $", "Un % menos", "Mira https://x.com", "Entra en www.x.com"})
    @DisplayName("Descarta cifras, precios y enlaces")
    void rejectsNumbersAndPrices(String reason) {
        assertThat(ReasonGuard.clean(reason)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Es GRATIS", "Tiene descuento", "En oferta", "És gratuït", "Amb descompte", "Has a discount",
            "Free of charge", "Con uno sconto", "È gratuito", "Mit Rabatt", "Kostenlos für alle", "Con descuentos"})
    @DisplayName("Descarta ofertas en los cinco idiomas")
    void rejectsOffers(String reason) {
        assertThat(ReasonGuard.clean(reason)).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("Descarta un motivo vacío")
    void rejectsBlank(String reason) {
        assertThat(ReasonGuard.clean(reason)).isEmpty();
    }

    @Test
    @DisplayName("Descarta un motivo de más de 300 caracteres")
    void rejectsLong() {
        assertThat(ReasonGuard.clean("a".repeat(301))).isEmpty();
        assertThat(ReasonGuard.clean("a".repeat(300))).isPresent();
    }
}
