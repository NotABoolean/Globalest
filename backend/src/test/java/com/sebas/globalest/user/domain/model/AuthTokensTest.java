package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.user.domain.port.in.LoginCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthTokensTest {

    @Test
    @DisplayName("IssuedToken debe aceptar valor y fecha válidos y ocultar el secreto en toString()")
    void shouldCreateIssuedTokenAndRedactToString() {
        Instant expiresAt = Instant.parse("2026-12-17T13:00:00Z");
        var token = new IssuedToken("eyJhbGciOiJIUzI1NiJ9.secret.sig", expiresAt);

        assertThat(token.value()).isEqualTo("eyJhbGciOiJIUzI1NiJ9.secret.sig");
        assertThat(token.expiresAt()).isEqualTo(expiresAt);
        assertThat(token.toString())
                .isEqualTo("IssuedToken[value=REDACTED, expiresAt=2026-12-17T13:00:00Z]")
                .doesNotContain("eyJhbGciOiJIUzI1NiJ9");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    @DisplayName("IssuedToken debe rechazar valores nulos o en blanco")
    void shouldRejectBlankIssuedTokenValue(String invalidValue) {
        assertThatThrownBy(() -> new IssuedToken(invalidValue, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("IssuedToken debe rechazar expiresAt nulo")
    void shouldRejectNullExpiresAt() {
        assertThatThrownBy(() -> new IssuedToken("valid-token", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("AuthTokens debe rechazar accessToken o refreshToken nulos")
    void shouldValidateAuthTokensNonNull() {
        var token = new IssuedToken("token-value", Instant.parse("2026-12-17T13:00:00Z"));

        var authTokens = new AuthTokens(token, token);
        assertThat(authTokens.accessToken()).isEqualTo(token);
        assertThat(authTokens.refreshToken()).isEqualTo(token);

        assertThatThrownBy(() -> new AuthTokens(null, token))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AuthTokens(token, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("LoginCommand debe aceptar email o username, hacer strip del identificador y ocultar rawPassword en toString()")
    void shouldValidateLoginCommandAndRedactPassword() {
        var email = new Email("sebas@globalest.com");
        var emailCommand = new LoginCommand(email, "SuperSecretPassword!");

        assertThat(emailCommand.identifier()).isEqualTo("sebas@globalest.com");
        assertThat(emailCommand.rawPassword()).isEqualTo("SuperSecretPassword!");
        assertThat(emailCommand.toString())
                .contains("sebas@globalest.com")
                .contains("rawPassword=REDACTED")
                .doesNotContain("SuperSecretPassword!");

        var usernameCommand = new LoginCommand("  sebas_travel  ", "SuperSecretPassword!");
        assertThat(usernameCommand.identifier()).isEqualTo("sebas_travel");
        assertThat(usernameCommand.toString())
                .contains("sebas_travel")
                .contains("rawPassword=REDACTED")
                .doesNotContain("SuperSecretPassword!");

        assertThatThrownBy(() -> new LoginCommand((Email) null, "SuperSecretPassword!"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LoginCommand((String) null, "SuperSecretPassword!"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginCommand("   ", "SuperSecretPassword!"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginCommand("a".repeat(256), "SuperSecretPassword!"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginCommand(email, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginCommand(email, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
