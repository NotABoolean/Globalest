package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.IssuedToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para crear, gastar y anular refresh tokens.
 *
 * <p>Para qué sirve: el login no tiene por qué saber que se guardan en Redis.
 *
 * <p>Por dentro: la implementa RedisRefreshTokenStore.
 */
public interface RefreshTokenStore {
    IssuedToken createAndStore(UUID userId, Instant now);
    Optional<UUID> consumeAndRevoke(String rawRefreshToken);
    void revoke(String rawRefreshToken);
}
