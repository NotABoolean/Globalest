package com.sebas.globalest.user.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "sebas@globalest.com",
            "viajero.experto@turismo.travel",
            "soporte@museo.museum",
            "usuario+tag@gmail.es",
            "info-global@agencia.co.uk"
    })//Casos de uso para el Pipeline de test de Junit

    @DisplayName("Debe crear un Email válido con diferentes extensiones y subdominios")
    void shouldCreateValidEmail(String validEmail) {
        var email = new Email(validEmail);
        assertThat(email.value()).isEqualTo(validEmail);
    }

    @Test
    @DisplayName("Debe normalizar el email eliminando espacios en los extremos y pasando a minúsculas")
    void shouldNormalizeEmailTrimmingAndLowercasing() {
        var email = new Email("   Sebas.Tovar@GLOBALEST.COM   ");
        assertThat(email.value()).isEqualTo("sebas.tovar@globalest.com");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "    \t  \n"})
    @DisplayName("Debe lanzar excepción si el email es nulo, vacío o solo espacios")
    void shouldRejectNullOrBlankEmail(String invalidEmail) {
        assertThatThrownBy(() -> new Email(invalidEmail))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("El correo no puede ser nulo ni estar vacío");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "sin_arroba.com",
            "sebas@",
            "@globalest.com",
            "sebas@globalest",
            "sebas@.com",
            "sebas@dominio.c"
    })
    @DisplayName("Debe rechazar correos con formato no válido")
    void shouldRejectInvalidFormat(String invalidFormat) {
        assertThatThrownBy(() -> new Email(invalidFormat))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("El formato del correo electrónico no es válido");
    }
}