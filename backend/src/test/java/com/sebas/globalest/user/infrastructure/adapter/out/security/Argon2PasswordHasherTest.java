package com.sebas.globalest.user.infrastructure.adapter.out.security;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Argon2PasswordHasherTest {

    private final Argon2PasswordHasher passwordHasher = new Argon2PasswordHasher();

    @Test
    @DisplayName("Debe generar hash Argon2id y verificar correctamente contraseñas válidas e inválidas")
    void shouldHashAndVerifyPasswordsUsingArgon2id() {
        var rawPassword = new Password("gato-negro-2026! 🌍");

        PasswordHash hash = passwordHasher.hash(rawPassword);

        assertThat(hash.value()).startsWith("$argon2id$");
        assertThat(passwordHasher.matches("gato-negro-2026! 🌍", hash)).isTrue();
        assertThat(passwordHasher.matches("WrongPassword2026!", hash)).isFalse();
        assertThat(passwordHasher.matches("short", hash)).isFalse();
    }

    @Test
    @DisplayName("Dos hashes de la misma contraseña deben ser distintos por el salt aleatorio")
    void shouldProduceDifferentHashesForSamePassword() {
        var rawPassword = new Password("gato-negro-2026!");

        PasswordHash firstHash = passwordHasher.hash(rawPassword);
        PasswordHash secondHash = passwordHasher.hash(rawPassword);

        assertThat(firstHash.value()).isNotEqualTo(secondHash.value());
        assertThat(passwordHasher.matches("gato-negro-2026!", firstHash)).isTrue();
        assertThat(passwordHasher.matches("gato-negro-2026!", secondHash)).isTrue();
    }
}
