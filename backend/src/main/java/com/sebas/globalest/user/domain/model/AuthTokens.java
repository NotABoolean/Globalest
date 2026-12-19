package com.sebas.globalest.user.domain.model;

import java.util.Objects;

/**
 * Qué es: la pareja de tokens que se entrega al iniciar o renovar la sesión.
 *
 * <p>Para qué sirve: agrupa el access token (corto, para usar la API) y el refresh token (largo, para
 * renovar).
 */
public record AuthTokens(IssuedToken accessToken, IssuedToken refreshToken) {
    public AuthTokens {
        Objects.requireNonNull(accessToken, "El access token no puede ser nulo.");
        Objects.requireNonNull(refreshToken, "El refresh token no puede ser nulo.");
    }
}
