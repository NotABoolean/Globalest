package com.sebas.globalest.assistant.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class VectorsTest {

    @Test
    @DisplayName("Mide la dirección, no el tamaño")
    void measuresDirection() {
        assertThat(Vectors.similarity(new float[]{1, 2}, new float[]{2, 4})).isCloseTo(1, within(1e-6));
        assertThat(Vectors.similarity(new float[]{1, 0}, new float[]{0, 3})).isCloseTo(0, within(1e-6));
        assertThat(Vectors.similarity(new float[]{0, 0}, new float[]{1, 1})).isZero();
    }

    @Test
    @DisplayName("Dos vectores de distinto tamaño vienen de modelos distintos: no se comparan")
    void rejectsDifferentSizes() {
        assertThatThrownBy(() -> Vectors.similarity(new float[]{1}, new float[]{1, 2}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
