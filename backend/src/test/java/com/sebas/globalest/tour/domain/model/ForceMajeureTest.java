package com.sebas.globalest.tour.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ForceMajeureTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("«Otro motivo» obliga a explicarlo")
    void shouldRequireANoteForOther(String note) {
        assertThatThrownBy(() -> new ForceMajeure(CancellationCategory.OTHER, note))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Los demás motivos no necesitan nota, y la nota se guarda sin espacios alrededor")
    void shouldKeepTheNoteOptionalAndTrimmed() {
        assertThat(new ForceMajeure(CancellationCategory.WEATHER, null).note()).isNull();
        assertThat(new ForceMajeure(CancellationCategory.WEATHER, "  ").note()).isNull();
        assertThat(new ForceMajeure(CancellationCategory.WEATHER, " lluvia ").note()).isEqualTo("lluvia");
    }

    @Test
    @DisplayName("Hace falta un motivo y la nota no pasa de 500 caracteres")
    void shouldRequireACategoryAndLimitTheNote() {
        assertThatThrownBy(() -> new ForceMajeure(null, "lluvia")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new ForceMajeure(CancellationCategory.OTHER, "a".repeat(500)).note()).hasSize(500);
        assertThatThrownBy(() -> new ForceMajeure(CancellationCategory.OTHER, "a".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
