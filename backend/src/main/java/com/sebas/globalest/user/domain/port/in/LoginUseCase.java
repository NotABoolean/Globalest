package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.AuthTokens;

/**
 * Qué es: la puerta de entrada para iniciar sesión.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa LoginService.
 */
public interface LoginUseCase {
    AuthTokens login(LoginCommand command);
}
