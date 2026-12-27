package com.sebas.globalest.user.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "gato-negro-2026!",
            "pass phrase with spaces",
            "  leading and trailing  ",
            "viaje🌍seguro✈️2026",
            "quince-letras15"
    })
    @DisplayName("Debe aceptar contraseñas válidas con espacios y emojis sin recortarlas")
    void shouldAcceptValidPasswordsIncludingSpacesAndEmojis(String rawPassword) {
        var password = new Password(rawPassword);

        assertThat(password.value()).isEqualTo(rawPassword);
    }

    @Test
    @DisplayName("Debe aceptar contraseñas de exactamente 128 caracteres")
    void shouldAcceptMaxLengthPassword() {
        String maxLengthPassword = "a".repeat(Password.MAX_LENGTH);

        var password = new Password(maxLengthPassword);

        assertThat(password.value()).hasSize(Password.MAX_LENGTH);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n  "})
    @DisplayName("Debe rechazar contraseñas nulas, vacías o en blanco")
    void shouldRejectNullOrBlankPasswords(String invalidPassword) {
        assertThatThrownBy(() -> new Password(invalidPassword))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("La contraseña no puede ser nula ni estar vacía.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"catorce-letras", "abc"})
    @DisplayName("Debe rechazar contraseñas menores de 15 caracteres")
    void shouldRejectPasswordsShorterThanMinLength(String shortPassword) {
        assertThatThrownBy(() -> new Password(shortPassword))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("La contraseña debe tener entre 15 y 128 caracteres.");
    }

    @Test
    @DisplayName("Debe rechazar contraseñas mayores de 128 caracteres")
    void shouldRejectPasswordsLongerThanMaxLength() {
        String tooLongPassword = "a".repeat(Password.MAX_LENGTH + 1);

        assertThatThrownBy(() -> new Password(tooLongPassword))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("La contraseña debe tener entre 15 y 128 caracteres.");
    }

    @Test
    @DisplayName("Debe ocultar el valor en toString() de Password y PasswordHash")
    void shouldRedactToStringForPasswordAndPasswordHash() {
        var password = new Password("MiSecreto-de-verdad");
        var passwordHash = new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$secrethash");

        assertThat(password.toString()).isEqualTo("Password[REDACTED]");
        assertThat(passwordHash.toString()).isEqualTo("PasswordHash[REDACTED]");
    }
}
