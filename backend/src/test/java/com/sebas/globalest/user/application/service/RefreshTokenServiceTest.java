package com.sebas.globalest.user.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.out.AccessTokenIssuer;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccessTokenIssuer accessTokenIssuer;

    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(
                refreshTokenStore,
                userRepository,
                accessTokenIssuer,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    @DisplayName("Refresh token válido debe consumirse, cargar el usuario y emitir tokens rotados")
    void shouldRotateTokensWhenRefreshTokenIsValid() {
        User user = UserTestDataBuilder.aUser().build();
        String rawRefreshToken = "valid-refresh-token";
        var newAccessToken = new IssuedToken("new-jwt", FIXED_NOW.plusSeconds(900));
        var newRefreshToken = new IssuedToken("new-refresh-token", FIXED_NOW.plusSeconds(604800));

        when(refreshTokenStore.consumeWithFamily(rawRefreshToken))
                .thenReturn(Optional.of(new RefreshTokenStore.ConsumedRefreshToken(user.getId(), "family-1")));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(accessTokenIssuer.issueAccessToken(user, FIXED_NOW)).thenReturn(newAccessToken);
        when(refreshTokenStore.createAndStore(user.getId(), "family-1", FIXED_NOW)).thenReturn(newRefreshToken);

        AuthTokens result = refreshTokenService.refresh(rawRefreshToken);

        assertThat(result.accessToken()).isEqualTo(newAccessToken);
        assertThat(result.refreshToken()).isEqualTo(newRefreshToken);
        verify(refreshTokenStore).consumeWithFamily(rawRefreshToken);
        verify(refreshTokenStore).createAndStore(user.getId(), "family-1", FIXED_NOW);
    }

    @Test
    @DisplayName("Refresh token inexistente, expirado o revocado debe lanzar InvalidRefreshTokenException")
    void shouldThrowWhenRefreshTokenCannotBeConsumed() {
        when(refreshTokenStore.consumeWithFamily("expired-or-revoked")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.refresh("expired-or-revoked"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(userRepository, accessTokenIssuer);
    }

    @Test
    @DisplayName("Usuario eliminado tras emisión del refresh token debe lanzar InvalidRefreshTokenException")
    void shouldThrowWhenUserNoLongerExists() {
        UUID deletedUserId = UuidV7.generate();
        when(refreshTokenStore.consumeWithFamily("orphan-token"))
                .thenReturn(Optional.of(new RefreshTokenStore.ConsumedRefreshToken(deletedUserId, "family-2")));
        when(userRepository.findById(deletedUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.refresh("orphan-token"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(accessTokenIssuer);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    @DisplayName("Refresh token nulo o en blanco debe lanzar InvalidRefreshTokenException")
    void shouldThrowOnNullOrBlankRefreshToken(String invalidToken) {
        assertThatThrownBy(() -> refreshTokenService.refresh(invalidToken))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(refreshTokenStore, userRepository, accessTokenIssuer);
    }
}
