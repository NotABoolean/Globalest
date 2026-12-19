package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RefreshTokenUseCase;
import com.sebas.globalest.user.domain.port.out.AccessTokenIssuer;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el servicio que renueva la sesión sin volver a pedir la contraseña.
 *
 * <p>Para qué sirve: cuando el access token caduca, cambia un refresh token válido por una pareja de
 * tokens nueva.
 *
 * <p>Por dentro: cada refresh token vale para un solo uso: se lee y se borra de Redis en la misma
 * operación. Si alguien intenta usarlo otra vez, ya no existe.
 */
@Service
@Transactional(readOnly = true)
public class RefreshTokenService implements RefreshTokenUseCase {

    private final RefreshTokenStore refreshTokenStore;
    private final UserRepository userRepository;
    private final AccessTokenIssuer accessTokenIssuer;
    private final Clock clock;

    public RefreshTokenService(
            RefreshTokenStore refreshTokenStore,
            UserRepository userRepository,
            AccessTokenIssuer accessTokenIssuer,
            Clock clock
    ) {
        this.refreshTokenStore = refreshTokenStore;
        this.userRepository = userRepository;
        this.accessTokenIssuer = accessTokenIssuer;
        this.clock = clock;
    }

    // refresh, se nutre de RefreshTokenStore, UserRepository, AccessTokenIssuer y Clock para enviar (AuthTokens) a -> AuthController (vía RefreshTokenUseCase)
    @Override
    public AuthTokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        // Leer y borrar a la vez. A partir de aquí el token viejo ya no sirve.
        UUID userId = refreshTokenStore.consumeAndRevoke(rawRefreshToken)
                .orElseThrow(InvalidRefreshTokenException::new);

        User user = userRepository.findById(userId)
                .orElseThrow(InvalidRefreshTokenException::new);

        Instant now = Instant.now(clock);
        IssuedToken accessToken = accessTokenIssuer.issueAccessToken(user, now);
        IssuedToken refreshToken = refreshTokenStore.createAndStore(user.getId(), now);

        return new AuthTokens(accessToken, refreshToken);
    }
}
