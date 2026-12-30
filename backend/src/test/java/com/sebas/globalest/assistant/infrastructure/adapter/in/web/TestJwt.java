package com.sebas.globalest.assistant.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.UUID;

/**
 * Una sesión válida para las pruebas de la API del asistente.
 */
final class TestJwt {

    private TestJwt() {
    }

    static String bearer(JwtEncoder encoder, JwtProperties properties, UUID userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(properties.issuer()).subject(userId.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(300)).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
