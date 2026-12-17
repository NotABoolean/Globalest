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
        var rawPassword = new Password("Globalest2026! 🌍");
        var wrongPassword = new Password("WrongPassword2026!");

        PasswordHash hash = passwordHasher.hash(rawPassword);

        assertThat(hash.value()).startsWith("$argon2id$");
        assertThat(passwordHasher.matches(rawPassword, hash)).isTrue();
        assertThat(passwordHasher.matches(wrongPassword, hash)).isFalse();
    }

    @Test
    @DisplayName("Dos hashes de la misma contraseña deben ser distintos por el salt aleatorio")
    void shouldProduceDifferentHashesForSamePassword() {
        var rawPassword = new Password("Globalest2026!");

        PasswordHash firstHash = passwordHasher.hash(rawPassword);
        PasswordHash secondHash = passwordHasher.hash(rawPassword);

        assertThat(firstHash.value()).isNotEqualTo(secondHash.value());
        assertThat(passwordHasher.matches(rawPassword, firstHash)).isTrue();
        assertThat(passwordHasher.matches(rawPassword, secondHash)).isTrue();
    }

    @Test
    @DisplayName("matchesRaw debe verificar contraseñas en texto plano sin construir Password VO")
    void shouldVerifyRawPasswordsWithMatchesRaw() {
        var rawPassword = new Password("Globalest2026!");
        PasswordHash hash = passwordHasher.hash(rawPassword);

        assertThat(passwordHasher.matchesRaw("Globalest2026!", hash)).isTrue();
        assertThat(passwordHasher.matchesRaw("short", hash)).isFalse();
    }
}
