package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.AuthTokens;

import java.time.Instant;

/**
 * Qué es: el JSON con los tokens que recibe el cliente al entrar o renovar.
 *
 * <p>Para qué sirve: "Bearer" indica que el access token se envía en la cabecera Authorization de cada
 * petición. En la web, refreshToken es null: viaja en una cookie que la página no puede leer.
 */
public record AuthTokensResponseDto(
        String tokenType,
        String accessToken,
        Instant accessTokenExpiresAt,
        String refreshToken,
        Instant refreshTokenExpiresAt
) {
    // from, se nutre de AuthTokens para enviar (AuthTokensResponseDto) a -> AuthController
    public static AuthTokensResponseDto from(AuthTokens tokens) {
        return new AuthTokensResponseDto(
                "Bearer",
                tokens.accessToken().value(),
                tokens.accessToken().expiresAt(),
                tokens.refreshToken().value(),
                tokens.refreshToken().expiresAt()
        );
    }

    public static AuthTokensResponseDto withoutRefreshToken(AuthTokens tokens) {
        return new AuthTokensResponseDto(
                "Bearer",
                tokens.accessToken().value(),
                tokens.accessToken().expiresAt(),
                null,
                tokens.refreshToken().expiresAt()
        );
    }
}
