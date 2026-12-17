package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.model.IssuedToken;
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
    @DisplayName("createAndStore debe guardar el digest SHA-256 en Redis con TTL sin exponer el token en claro")
    void shouldStoreHashedRefreshTokenWithTtl() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID userId = UuidV7.generate();
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        IssuedToken token = store.createAndStore(userId, now);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(keyCaptor.capture(), eq(userId.toString()), eq(REFRESH_TTL));

        String storedKey = keyCaptor.getValue();
        assertThat(storedKey).startsWith("globalest:auth:refresh:");
        assertThat(storedKey).doesNotContain(token.value());
        assertThat(storedKey.substring("globalest:auth:refresh:".length())).matches("^[0-9a-f]{64}$");
        assertThat(storedKey).isEqualTo("globalest:auth:refresh:" + sha256Hex(token.value()));
        assertThat(token.expiresAt()).isEqualTo(now.plus(REFRESH_TTL));
    }

    @Test
    @DisplayName("consumeAndRevoke debe calcular el hash y ejecutar getAndDelete devolviendo el UUID")
    void shouldConsumeAndRevokeAtomically() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID userId = UuidV7.generate();
        String rawToken = "raw-refresh-token-sample";
        String expectedKey = "globalest:auth:refresh:" + sha256Hex(rawToken);

        when(valueOperations.getAndDelete(expectedKey)).thenReturn(userId.toString());

        Optional<UUID> result = store.consumeAndRevoke("  " + rawToken + "  ");

        assertThat(result).contains(userId);
        verify(valueOperations).getAndDelete(expectedKey);
    }

    @Test
    @DisplayName("consumeAndRevoke debe devolver Optional.empty() si no existe o si la entrada está en blanco")
    void shouldReturnEmptyOnMissOrBlankInput() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);

        assertThat(store.consumeAndRevoke("missing-token")).isEmpty();
        assertThat(store.consumeAndRevoke(null)).isEmpty();
        assertThat(store.consumeAndRevoke("   ")).isEmpty();
    }

    @Test
    @DisplayName("revoke debe borrar la clave hasheada en Redis e ignorar entradas en blanco")
    void shouldRevokeHashedKeyAndIgnoreBlank() throws Exception {
        String rawToken = "token-to-revoke";
        String expectedKey = "globalest:auth:refresh:" + sha256Hex(rawToken);

        store.revoke(rawToken);
        verify(redisTemplate).delete(expectedKey);

        store.revoke("   ");
        store.revoke(null);
        verifyNoInteractions(valueOperations);
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
