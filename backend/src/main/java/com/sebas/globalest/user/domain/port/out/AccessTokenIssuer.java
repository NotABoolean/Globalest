package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.User;
import java.time.Instant;

/**
 * Qué es: lo que el dominio necesita para crear el token corto de acceso.
 *
 * <p>Para qué sirve: el login no tiene por qué saber cómo se construye un JWT.
 *
 * <p>Por dentro: la implementa NimbusAccessTokenIssuer.
 */
public interface AccessTokenIssuer {
    IssuedToken issueAccessToken(User user, Instant now);
}
