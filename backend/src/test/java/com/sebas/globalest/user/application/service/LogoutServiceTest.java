package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class LogoutServiceTest {

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @InjectMocks
    private LogoutService logoutService;

    @Test
    @DisplayName("Logout con token válido debe revocarlo en RefreshTokenStore")
    void shouldRevokeRefreshToken() {
        logoutService.logout("valid-refresh-token");

        verify(refreshTokenStore).revoke("valid-refresh-token");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("Logout con token nulo o en blanco debe lanzar IllegalArgumentException")
    void shouldRejectNullOrBlankRefreshToken(String invalidToken) {
        assertThatThrownBy(() -> logoutService.logout(invalidToken))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(refreshTokenStore);
    }
}
