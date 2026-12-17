package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.AuthTokens;

import java.time.Instant;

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
}
