package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.port.in.LogoutUseCase;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.springframework.stereotype.Service;

@Service
public class LogoutService implements LogoutUseCase {

    private final RefreshTokenStore refreshTokenStore;

    public LogoutService(RefreshTokenStore refreshTokenStore) {
        this.refreshTokenStore = refreshTokenStore;
    }

    // logout, se nutre de String (rawRefreshToken) y RefreshTokenStore para enviar (void) a -> AuthController (vía LogoutUseCase)
    @Override
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new IllegalArgumentException("El refresh token es obligatorio.");
        }
        refreshTokenStore.revoke(rawRefreshToken);
    }
}
