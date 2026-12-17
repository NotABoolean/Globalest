package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "globalest:auth:refresh:";
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final JwtProperties jwtProperties;

    public RedisRefreshTokenStore(StringRedisTemplate redisTemplate, JwtProperties jwtProperties) {
        this.redisTemplate = redisTemplate;
        this.jwtProperties = jwtProperties;
    }

    // createAndStore, se nutre de UUID, Instant, SecureRandom, JwtProperties, sha256Hex y StringRedisTemplate para enviar (IssuedToken) a -> LoginService y RefreshTokenService (vía RefreshTokenStore)
    @Override
    public IssuedToken createAndStore(UUID userId, Instant now) {
        Objects.requireNonNull(userId, "El identificador de usuario no puede ser nulo.");
        Objects.requireNonNull(now, "El instante de emisión no puede ser nulo.");

        byte[] randomBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        String key = KEY_PREFIX + sha256Hex(rawToken);
        redisTemplate.opsForValue().set(key, userId.toString(), jwtProperties.refreshTokenTtl());

        return new IssuedToken(rawToken, now.plus(jwtProperties.refreshTokenTtl()));
    }

    // consumeAndRevoke, se nutre de String (rawRefreshToken), sha256Hex y StringRedisTemplate para enviar (Optional<UUID>) a -> RefreshTokenService (vía RefreshTokenStore)
    @Override
    public Optional<UUID> consumeAndRevoke(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Optional.empty();
        }
        String key = KEY_PREFIX + sha256Hex(rawRefreshToken.strip());
        String userIdValue = redisTemplate.opsForValue().getAndDelete(key);
        if (userIdValue == null) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(userIdValue));
    }

    // revoke, se nutre de String (rawRefreshToken), sha256Hex y StringRedisTemplate para enviar (void) a -> LogoutService (vía RefreshTokenStore)
    @Override
    public void revoke(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String key = KEY_PREFIX + sha256Hex(rawRefreshToken.strip());
        redisTemplate.delete(key);
    }

    // sha256Hex, se nutre de String y MessageDigest (SHA-256) para enviar (String) a -> RedisRefreshTokenStore (createAndStore, consumeAndRevoke y revoke)
    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
