package com.sebas.globalest.shared.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Qué es: los ajustes de los tokens, leídos de application.properties.
 *
 * <p>Para qué sirve: reúne la clave secreta, el emisor y cuánto dura cada token.
 *
 * <p>Por dentro: si la clave es corta o falta un dato, la aplicación no arranca. Es mejor enterarse al
 * arrancar que funcionar de forma insegura.
 */
@ConfigurationProperties(prefix = "globalest.security.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl
) {
    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("El secreto JWT debe tener al menos 32 bytes (256 bits) para HS256.");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("El issuer JWT es obligatorio.");
        }
        if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
            throw new IllegalArgumentException("El TTL del access token debe ser positivo.");
        }
        if (refreshTokenTtl == null || refreshTokenTtl.isZero() || refreshTokenTtl.isNegative()) {
            throw new IllegalArgumentException("El TTL del refresh token debe ser positivo.");
        }
    }
}
