package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

/**
 * Qué es: el almacén de refresh tokens en Redis con detección de reutilización por familia de sesión.
 *
 * <p>Para qué sirve: permite renovar la sesión, anularla y cortar la cadena entera si alguien intenta
 * reutilizar un token antiguo ya rotado (señal de robo de sesión).
 *
 * <p>Por dentro: genera un token al azar, se lo entrega al cliente y guarda en Redis solo su huella
 * SHA-256 junto con el id de familia ({@code userId|familyId}). Cada familia apunta al hash activo
 * actual ({@code globalest:auth:family:<familyId>}). Cuando un token se consume, su hash se marca como
 * usado; si vuelve a presentarse, se revoca el token activo de esa familia.
 */
@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final Logger log = LoggerFactory.getLogger(RedisRefreshTokenStore.class);
    private static final String KEY_PREFIX = "globalest:auth:refresh:";
    private static final String USED_KEY_PREFIX = "globalest:auth:refresh:used:";
    private static final String FAMILY_KEY_PREFIX = "globalest:auth:family:";
    private static final String VALUE_SEPARATOR = "|";
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final JwtProperties jwtProperties;

    public RedisRefreshTokenStore(StringRedisTemplate redisTemplate, JwtProperties jwtProperties) {
        this.redisTemplate = redisTemplate;
        this.jwtProperties = jwtProperties;
    }

    // createAndStore, inicia una nueva familia de sesión y guarda solo SHA-256 en Redis
    @Override
    public IssuedToken createAndStore(UUID userId, Instant now) {
        return createAndStore(userId, UUID.randomUUID().toString(), now);
    }

    // createAndStore con familyId, emite un token rotado dentro de la misma cadena de sesión
    @Override
    public IssuedToken createAndStore(UUID userId, String familyId, Instant now) {
        Objects.requireNonNull(userId, "El identificador de usuario no puede ser nulo.");
        Objects.requireNonNull(now, "El instante de emisión no puede ser nulo.");
        String effectiveFamilyId = (familyId == null || familyId.isBlank())
                ? UUID.randomUUID().toString()
                : familyId;

        byte[] randomBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        String hash = sha256Hex(rawToken);

        String storedValue = userId + VALUE_SEPARATOR + effectiveFamilyId;
        redisTemplate.opsForValue().set(KEY_PREFIX + hash, storedValue, jwtProperties.refreshTokenTtl());
        redisTemplate.opsForValue().set(FAMILY_KEY_PREFIX + effectiveFamilyId, hash, jwtProperties.refreshTokenTtl());

        return new IssuedToken(rawToken, now.plus(jwtProperties.refreshTokenTtl()));
    }

    @Override
    public Optional<UUID> consumeAndRevoke(String rawRefreshToken) {
        return consumeWithFamily(rawRefreshToken).map(ConsumedRefreshToken::userId);
    }

    // consumeWithFamily, borra atómicamente el token y detecta reutilización de tokens ya rotados
    @Override
    public Optional<ConsumedRefreshToken> consumeWithFamily(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Optional.empty();
        }
        String hash = sha256Hex(rawRefreshToken.strip());
        String key = KEY_PREFIX + hash;

        // Una sola operación: aunque lleguen dos peticiones a la vez con el mismo token, solo una lo
        // consigue.
        String storedValue = redisTemplate.opsForValue().getAndDelete(key);
        if (storedValue == null) {
            revokeFamilyIfReused(hash);
            return Optional.empty();
        }

        ConsumedRefreshToken parsed = parseStoredValue(storedValue);
        if (parsed.familyId() != null) {
            redisTemplate.opsForValue().set(USED_KEY_PREFIX + hash, parsed.familyId(), jwtProperties.refreshTokenTtl());
        }
        return Optional.of(parsed);
    }

    // revoke, borra el token activo y limpia el puntero de familia si corresponde
    @Override
    public void revoke(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String key = KEY_PREFIX + sha256Hex(rawRefreshToken.strip());
        String storedValue = redisTemplate.opsForValue().getAndDelete(key);
        if (storedValue != null) {
            ConsumedRefreshToken parsed = parseStoredValue(storedValue);
            if (parsed.familyId() != null) {
                redisTemplate.delete(FAMILY_KEY_PREFIX + parsed.familyId());
            }
        }
    }

    private void revokeFamilyIfReused(String tokenHash) {
        String compromisedFamilyId = redisTemplate.opsForValue().get(USED_KEY_PREFIX + tokenHash);
        if (compromisedFamilyId == null || compromisedFamilyId.isBlank()) {
            return;
        }
        String activeHash = redisTemplate.opsForValue().getAndDelete(FAMILY_KEY_PREFIX + compromisedFamilyId);
        if (activeHash != null && !activeHash.isBlank()) {
            redisTemplate.delete(KEY_PREFIX + activeHash);
        }
        log.warn("Reutilización detectada de refresh token ya rotado; familia de sesión revocada.");
    }

    private static ConsumedRefreshToken parseStoredValue(String storedValue) {
        int sep = storedValue.indexOf(VALUE_SEPARATOR);
        if (sep < 0) {
            return new ConsumedRefreshToken(UUID.fromString(storedValue), null);
        }
        UUID userId = UUID.fromString(storedValue.substring(0, sep));
        String familyId = storedValue.substring(sep + 1);
        return new ConsumedRefreshToken(userId, familyId.isBlank() ? null : familyId);
    }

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
