package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.AuthTokens;

/**
 * Qué es: la puerta de entrada para renovar la sesión.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa RefreshTokenService.
 */
public interface RefreshTokenUseCase {
    AuthTokens refresh(String rawRefreshToken);
}
