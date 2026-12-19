package com.sebas.globalest.user.domain.port.in;

/**
 * Qué es: la puerta de entrada para cerrar sesión.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa LogoutService.
 */
public interface LogoutUseCase {
    void logout(String rawRefreshToken);
}
