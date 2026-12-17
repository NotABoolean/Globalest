package com.sebas.globalest.user.infrastructure.adapter.out.security;

import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NimbusAccessTokenIssuerTest {

    private static final String VALID_SECRET = "globalest-test-secret-key-with-at-least-32-bytes!";
    private static final String OTHER_SECRET = "another-totally-different-secret-with-32-bytes!!";
    private static final String ISSUER = "https://api.globalest.com";

    private final JwtProperties props = new JwtProperties(
            VALID_SECRET,
            ISSUER,
            Duration.ofMinutes(15),
            Duration.ofDays(7)
    );
    private final JwtCodecConfig codecConfig = new JwtCodecConfig();
    private final JwtEncoder encoder = codecConfig.jwtEncoder(props);
    private final JwtDecoder decoder = codecConfig.jwtDecoder(props);
    private final NimbusAccessTokenIssuer issuer = new NimbusAccessTokenIssuer(encoder, props);

    @Test
    @DisplayName("Debe emitir un JWT HS256 válido con sub, email, username, role, iss, exp y jti")
    void shouldIssueValidJwtWithExpectedClaims() {
        var user = UserTestDataBuilder.aUser().build();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        IssuedToken issued = issuer.issueAccessToken(user, now);
        Jwt decoded = decoder.decode(issued.value());

        assertThat(issued.expiresAt()).isEqualTo(now.plus(Duration.ofMinutes(15)));
        assertThat(decoded.getSubject()).isEqualTo(user.getId().toString());
        assertThat(decoded.getClaimAsString("email")).isEqualTo(user.getEmail().value());
        assertThat(decoded.getClaimAsString("username")).isEqualTo(user.getUsername());
        assertThat(decoded.getClaimAsString("role")).isEqualTo(user.getRole().name());
        assertThat(decoded.getIssuer().toString()).isEqualTo(ISSUER);
        assertThat(decoded.getExpiresAt()).isEqualTo(issued.expiresAt());
        assertThat(decoded.getId()).isNotBlank();
    }

    @Test
    @DisplayName("Debe rechazar tokens con firma alterada o firmados con otro secreto")
    void shouldRejectTamperedOrForeignTokens() {
        var user = UserTestDataBuilder.aUser().build();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        IssuedToken issued = issuer.issueAccessToken(user, now);

        String tampered = issued.value().substring(0, issued.value().length() - 4) + "AAAA";
        assertThatThrownBy(() -> decoder.decode(tampered))
                .isInstanceOf(JwtException.class);

        JwtProperties otherProps = new JwtProperties(OTHER_SECRET, ISSUER, Duration.ofMinutes(15), Duration.ofDays(7));
        JwtDecoder otherDecoder = codecConfig.jwtDecoder(otherProps);
        assertThatThrownBy(() -> otherDecoder.decode(issued.value()))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("JwtProperties debe rechazar secretos menores de 32 bytes y TTLs no positivos")
    void shouldRejectWeakSecretOrNonPositiveTtls() {
        assertThatThrownBy(() -> new JwtProperties("too-short-secret", ISSUER, Duration.ofMinutes(15), Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtProperties(VALID_SECRET, ISSUER, Duration.ZERO, Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtProperties(VALID_SECRET, ISSUER, Duration.ofMinutes(15), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
