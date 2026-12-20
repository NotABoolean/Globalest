package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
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
import org.springframework.data.redis.core.ValueOperations;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRefreshTokenStoreTest {

    private static final Duration REFRESH_TTL = Duration.ofDays(7);

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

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
    @DisplayName("createAndStore debe guardar el digest SHA-256 con su familia en Redis y TTL sin exponer el token en claro")
    void shouldStoreHashedRefreshTokenWithFamilyAndTtl() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID userId = UuidV7.generate();
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        IssuedToken token = store.createAndStore(userId, "family-123", now);

        String expectedHash = sha256Hex(token.value());
        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq("globalest:auth:refresh:" + expectedHash), valueCaptor.capture(), eq(REFRESH_TTL));
        verify(valueOperations).set("globalest:auth:family:family-123", expectedHash, REFRESH_TTL);

        assertThat(valueCaptor.getValue()).isEqualTo(userId + "|family-123");
        assertThat(expectedHash).matches("^[0-9a-f]{64}$");
        assertThat(token.expiresAt()).isEqualTo(now.plus(REFRESH_TTL));
    }

    @Test
    @DisplayName("consumeWithFamily debe consumir atómicamente, marcar el hash como usado y devolver usuario y familia")
    void shouldConsumeAndMarkHashAsUsed() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID userId = UuidV7.generate();
        String rawToken = "raw-refresh-token-sample";
        String expectedHash = sha256Hex(rawToken);
        String expectedKey = "globalest:auth:refresh:" + expectedHash;

        when(valueOperations.getAndDelete(expectedKey)).thenReturn(userId + "|family-abc");

        Optional<RefreshTokenStore.ConsumedRefreshToken> result = store.consumeWithFamily("  " + rawToken + "  ");

        assertThat(result).contains(new RefreshTokenStore.ConsumedRefreshToken(userId, "family-abc"));
        verify(valueOperations).getAndDelete(expectedKey);
        verify(valueOperations).set("globalest:auth:refresh:used:" + expectedHash, "family-abc", REFRESH_TTL);
    }

    @Test
    @DisplayName("consumeWithFamily debe revocar toda la familia si se reutiliza un token ya rotado")
    void shouldRevokeFamilyWhenReusedTokenIsPresented() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String oldRawToken = "already-rotated-token";
        String oldHash = sha256Hex(oldRawToken);
        String activeHash = "active-hash-in-family";

        when(valueOperations.getAndDelete("globalest:auth:refresh:" + oldHash)).thenReturn(null);
        when(valueOperations.get("globalest:auth:refresh:used:" + oldHash)).thenReturn("compromised-family");
        when(valueOperations.getAndDelete("globalest:auth:family:compromised-family")).thenReturn(activeHash);

        Optional<RefreshTokenStore.ConsumedRefreshToken> result = store.consumeWithFamily(oldRawToken);

        assertThat(result).isEmpty();
        verify(redisTemplate).delete("globalest:auth:refresh:" + activeHash);
    }

    @Test
    @DisplayName("consumeAndRevoke debe devolver Optional.empty() si no existe o si la entrada está en blanco")
    void shouldReturnEmptyOnMissOrBlankInput() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete(anyString())).thenReturn(null);
        when(valueOperations.get(anyString())).thenReturn(null);

        assertThat(store.consumeAndRevoke("missing-token")).isEmpty();
        assertThat(store.consumeAndRevoke(null)).isEmpty();
        assertThat(store.consumeAndRevoke("   ")).isEmpty();
    }

    @Test
    @DisplayName("revoke debe borrar la clave hasheada y su familia en Redis e ignorar entradas en blanco")
    void shouldRevokeHashedKeyAndIgnoreBlank() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String rawToken = "token-to-revoke";
        String expectedKey = "globalest:auth:refresh:" + sha256Hex(rawToken);
        UUID userId = UuidV7.generate();
        when(valueOperations.getAndDelete(expectedKey)).thenReturn(userId + "|family-logout");

        store.revoke(rawToken);
        verify(valueOperations).getAndDelete(expectedKey);
        verify(redisTemplate).delete("globalest:auth:family:family-logout");

        store.revoke("   ");
        store.revoke(null);
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
