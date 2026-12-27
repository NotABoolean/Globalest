package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRefreshTokenStoreTest {

    private static final Duration REFRESH_TTL = Duration.ofDays(7);

    @Mock
    private StringRedisTemplate redisTemplate;

    private RedisRefreshTokenStore store;

    @BeforeEach
    void setUp() {
        var props = new JwtProperties(
                "globalest-test-secret-key-with-at-least-32-bytes!",
                "https://api.globalest.com",
                Duration.ofMinutes(15),
                REFRESH_TTL
        );
        store = new RedisRefreshTokenStore(redisTemplate, props);
    }

    @Test
    @DisplayName("createAndStore ejecuta script Lua atómico guardando SHA-256, familia y TTL")
    void shouldStoreHashedRefreshTokenAtomicallyWithLua() throws Exception {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any())).thenReturn(1L);
        UUID userId = UuidV7.generate();
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        IssuedToken token = store.createAndStore(userId, "family-123", now);

        String expectedHash = sha256Hex(token.value());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate).execute(
                any(RedisScript.class),
                keysCaptor.capture(),
                eq(userId + "|family-123"),
                eq(expectedHash),
                eq(String.valueOf(REFRESH_TTL.toMillis())),
                eq("family-123"),
                eq(String.valueOf(now.toEpochMilli()))
        );
        assertThat(keysCaptor.getValue()).containsExactly(
                "globalest:auth:refresh:" + expectedHash,
                "globalest:auth:family:family-123",
                "globalest:auth:family:revoked:family-123",
                "globalest:auth:user:" + userId
        );
        assertThat(expectedHash).matches("^[0-9a-f]{64}$");
        assertThat(token.expiresAt()).isEqualTo(now.plus(REFRESH_TTL));
    }

    @Test
    @DisplayName("createAndStore impide resucitar una familia revocada")
    void shouldRejectRevokedFamilyOnCreate() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any())).thenReturn(0L);

        assertThatThrownBy(() -> store.createAndStore(UuidV7.generate(), "revoked-fam", Instant.now()))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    @DisplayName("consumeWithFamily devuelve usuario y familia cuando el script Lua retorna OK")
    void shouldConsumeAndMarkHashAsUsedAtomically() throws Exception {
        UUID userId = UuidV7.generate();
        String rawToken = "raw-refresh-token-sample";
        String expectedHash = sha256Hex(rawToken);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any()))
                .thenReturn(List.of("OK", userId + "|family-abc"));

        Optional<RefreshTokenStore.ConsumedRefreshToken> result = store.consumeWithFamily("  " + rawToken + "  ");

        assertThat(result).contains(new RefreshTokenStore.ConsumedRefreshToken(userId, "family-abc"));
        verify(redisTemplate).execute(
                any(RedisScript.class),
                eq(List.of(
                        "globalest:auth:refresh:" + expectedHash,
                        "globalest:auth:refresh:used:" + expectedHash,
                        "globalest:auth:refresh:grace:" + expectedHash
                )),
                eq(String.valueOf(REFRESH_TTL.toMillis())),
                eq("globalest:auth:refresh:"),
                eq("globalest:auth:family:"),
                eq("globalest:auth:family:revoked:"),
                eq("10000")
        );
    }

    @Test
    @DisplayName("consumeWithFamily devuelve vacío ante REUSED, GRACE o MISS y evita llamar a Redis si viene vacío")
    void shouldReturnEmptyOnReuseOrMissOrBlank() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any()))
                .thenReturn(List.of("REUSED", "compromised-family"))
                .thenReturn(List.of("GRACE", ""))
                .thenReturn(List.of("MISS", ""));

        assertThat(store.consumeWithFamily("already-rotated-token")).isEmpty();
        assertThat(store.consumeWithFamily("just-rotated-token")).isEmpty();
        assertThat(store.consumeAndRevoke("missing-token")).isEmpty();
        assertThat(store.consumeAndRevoke(null)).isEmpty();
        assertThat(store.consumeAndRevoke("   ")).isEmpty();
    }

    @Test
    @DisplayName("revoke ejecuta script Lua de revocación e ignora entradas en blanco")
    void shouldRevokeHashedKeyAtomicallyAndIgnoreBlank() throws Exception {
        String rawToken = "token-to-revoke";
        String expectedHash = sha256Hex(rawToken);

        store.revoke(rawToken);
        verify(redisTemplate).execute(
                any(RedisScript.class),
                eq(List.of("globalest:auth:refresh:" + expectedHash)),
                eq(String.valueOf(REFRESH_TTL.toMillis())),
                eq("globalest:auth:family:"),
                eq("globalest:auth:family:revoked:")
        );

        store.revoke("   ");
        store.revoke(null);
    }

    @Test
    @DisplayName("No interactúa con Redis si el token está vacío en consume")
    void shouldSkipRedisOnBlankConsume() {
        assertThat(store.consumeWithFamily("")).isEmpty();
        verifyNoInteractions(redisTemplate);
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
