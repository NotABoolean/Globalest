package com.sebas.globalest.assistant.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TravelerWishTest {

    @Test
    @DisplayName("Quita los espacios de los extremos")
    void trimsText() {
        assertThat(TravelerWish.of("  algo tranquilo ", "es").text()).isEqualTo("algo tranquilo");
    }

    @Test
    @DisplayName("Admite de 3 a 300 caracteres, sin contar los extremos")
    void rejectsBadLength() {
        assertThatThrownBy(() -> TravelerWish.of(null, "es")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TravelerWish.of("  a  ", "es")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TravelerWish.of("a".repeat(301), "es")).isInstanceOf(IllegalArgumentException.class);
        assertThat(TravelerWish.of("mar", "es").text()).isEqualTo("mar");
        assertThat(TravelerWish.of("a".repeat(300), "es").text()).hasSize(300);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"fr", "ES", ""})
    @DisplayName("Solo admite los cinco idiomas de la app")
    void rejectsUnknownLanguage(String language) {
        assertThatThrownBy(() -> TravelerWish.of("algo tranquilo", language))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana@correo.com", "+34 600 123 456", "600123456", "600-12-34-56", "https://x.com/a", "www.x.com",
            "mipagina.com/ana", "mipagina.com", "t.me/ana", "(415) 555-2671", "612 - 345 - 678", "612/345/678", "612  345  678",
            "61-23-45-67-89", "600\u00A0123\u00A0456", "６００１２３４５６", "600\u200B123\u200B456"})
    @DisplayName("Quita correos, teléfonos y enlaces antes de que salgan de casa")
    void removesContactData(String secret) {
        assertThat(TravelerWish.of("quiero mar, escríbeme a " + secret + " gracias", "es").text())
                .doesNotContain(secret)
                .isEqualTo("quiero mar, escríbeme a … gracias");
    }

    @ParameterizedTest
    @ValueSource(strings = {"un tour de 2 horas", "grupo de 12", "arte del siglo 19", "el 30/12/2026", "del 30-12-2026 al 02-01-2027",
            "30/12/2026 - 02/01/2027", "el 2026-12-30 18:30", "calma.Quiero mar", "mar.me gusta"})
    @DisplayName("Conserva los números que ayudan a buscar")
    void keepsUsefulNumbers(String text) {
        assertThat(TravelerWish.of(text, "es").text()).isEqualTo(text);
    }

    @Test
    @DisplayName("Una frase con solo datos de contacto no dice nada")
    void rejectsOnlyContactData() {
        assertThatThrownBy(() -> TravelerWish.of("ana@correo.com", "es")).isInstanceOf(IllegalArgumentException.class);
    }
}
