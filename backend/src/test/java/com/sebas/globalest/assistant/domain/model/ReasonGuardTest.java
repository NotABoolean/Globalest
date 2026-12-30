package com.sebas.globalest.assistant.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReasonGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {"Va de historia y evita las horas con más gente.", "A crowd-free walk", "Muestra cómo vive el barrio.", "Free of crowds", "Un promontorio con vistas"})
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
            "Free of charge", "Con uno sconto", "È gratuito", "Mit Rabatt", "Kostenlos für alle", "Con descuentos",
            "Entra en oficinas-baratas.com", "Reserva en t.me/guia", "A mitad de precio", "Es el más barato", "Está rebajado",
            "Sin coste para ti", "Half price today", "It is free", "Offerta speciale", "Angebot der Woche", "Umsonst",
            "Ermäßigt", "Ahorra un ﹪", "gra\u200Btis", "gra\u00ADtis", "Amb rebaixa", "Più economico", "Very cheap", "Sehr günstig"})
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

    @ParameterizedTest
    @ValueSource(strings = {"Ahora por solo 5 EUR", "Precio especial: solo 9 hoy", "un 50 % menos", "mira en mitour.com"})
    @DisplayName("Una cita tampoco puede anunciar precios")
    void detectsOffersInQuotes(String quote) {
        assertThat(ReasonGuard.isOffer(quote)).isTrue();
        assertThat(ReasonGuard.isOffer("Ruta circular de 12 km por los riscos")).isFalse();
    }
}
