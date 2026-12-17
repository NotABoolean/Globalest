package com.sebas.globalest.user.domain.model;

import java.util.Objects;

public record AuthTokens(IssuedToken accessToken, IssuedToken refreshToken) {
    public AuthTokens {
        Objects.requireNonNull(accessToken, "El access token no puede ser nulo.");
        Objects.requireNonNull(refreshToken, "El refresh token no puede ser nulo.");
    }
}
