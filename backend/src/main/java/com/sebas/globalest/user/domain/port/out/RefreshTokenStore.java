package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.IssuedToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenStore {
    IssuedToken createAndStore(UUID userId, Instant now);
    Optional<UUID> consumeAndRevoke(String rawRefreshToken);
    void revoke(String rawRefreshToken);
}
