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
    record ConsumedRefreshToken(UUID userId, String familyId) {
    }

    IssuedToken createAndStore(UUID userId, Instant now);

    default IssuedToken createAndStore(UUID userId, String familyId, Instant now) {
        return createAndStore(userId, now);
    }

    Optional<UUID> consumeAndRevoke(String rawRefreshToken);

    default Optional<ConsumedRefreshToken> consumeWithFamily(String rawRefreshToken) {
        return consumeAndRevoke(rawRefreshToken).map(userId -> new ConsumedRefreshToken(userId, null));
    }

    void revoke(String rawRefreshToken);

    /**
     * Cierra todas las sesiones de un usuario, en todos sus dispositivos.
     */
    void revokeAll(UUID userId);
}
