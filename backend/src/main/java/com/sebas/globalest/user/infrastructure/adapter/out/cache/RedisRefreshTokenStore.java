package com.sebas.globalest.user.infrastructure.adapter.out.cache;

import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: el almacén de refresh tokens en Redis con detección atómica de reutilización por familia.
 *
 * <p>Para qué sirve: permite renovar la sesión, anularla y cortar la cadena entera si alguien intenta
 * reutilizar un token antiguo ya rotado (señal de robo de sesión).
 *
 * <p>Por dentro: las operaciones (crear, consumir/rotar, revocar y revocar todas) se ejecutan como scripts Lua
 * atómicos dentro de Redis. Así se cierran las ventanas de carrera entre {@code GETDEL}, la marca
 * {@code refresh:used:} y {@code family:revoked:}, impidiendo resucitar una familia comprometida.
 *
 * <p>Margen: si un token gastado se repite en los 10 segundos siguientes, se rechaza pero no se cierra la
 * sesión, porque suele ser un accidente (dos peticiones a la vez). A cambio, un robo que ocurra justo en
 * ese margen no se detecta en ese momento.
 */
@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final Logger log = LoggerFactory.getLogger(RedisRefreshTokenStore.class);
    // Seis claves coordinadas para detectar robos y evitar carreras:
    //  - refresh:<hash>: token válido actual ("userId|familyId").
    //  - refresh:used:<hash>: tokens ya gastados; si vuelven a llegar, se revoca la familia.
    //  - refresh:grace:<hash>: existe solo durante el margen; mientras está, repetir el token no revoca nada.
    //  - family:<familyId>: apunta al hash activo actual de la cadena.
    //  - family:revoked:<familyId>: lápida que impide emitir nuevos tokens en una familia revocada.
    //  - user:<userId>: las familias abiertas de un usuario, para poder cerrarlas todas a la vez.
    private static final String KEY_PREFIX = "globalest:auth:refresh:";
    private static final String USED_KEY_PREFIX = "globalest:auth:refresh:used:";
    private static final String GRACE_KEY_PREFIX = "globalest:auth:refresh:grace:";
    private static final String FAMILY_KEY_PREFIX = "globalest:auth:family:";
    private static final String REVOKED_FAMILY_PREFIX = "globalest:auth:family:revoked:";
    private static final String USER_FAMILIES_PREFIX = "globalest:auth:user:";
    private static final String VALUE_SEPARATOR = "|";
    private static final int TOKEN_BYTES = 32;
    private static final Duration REUSE_GRACE = Duration.ofSeconds(10);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final DefaultRedisScript<Long> CREATE_SCRIPT = buildCreateScript();
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> CONSUME_SCRIPT = buildConsumeScript();
    private static final DefaultRedisScript<Long> REVOKE_SCRIPT = buildRevokeScript();
    private static final DefaultRedisScript<Long> REVOKE_ALL_SCRIPT = buildRevokeAllScript();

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

    // createAndStore con familyId, emite un token rotado dentro de la misma cadena de sesión de forma atómica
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
        String ttlMs = String.valueOf(jwtProperties.refreshTokenTtl().toMillis());

        Long created = redisTemplate.execute(
                CREATE_SCRIPT,
                List.of(
                        KEY_PREFIX + hash,
                        FAMILY_KEY_PREFIX + effectiveFamilyId,
                        REVOKED_FAMILY_PREFIX + effectiveFamilyId,
                        USER_FAMILIES_PREFIX + userId
                ),
                storedValue,
                hash,
                ttlMs,
                effectiveFamilyId,
                String.valueOf(now.toEpochMilli())
        );
        if (created == null || created == 0L) {
            throw new InvalidRefreshTokenException();
        }

        return new IssuedToken(rawToken, now.plus(jwtProperties.refreshTokenTtl()));
    }

    @Override
    public Optional<UUID> consumeAndRevoke(String rawRefreshToken) {
        return consumeWithFamily(rawRefreshToken).map(ConsumedRefreshToken::userId);
    }

    // consumeWithFamily, consume atómicamente el token, marca "used:" en la misma transacción Lua o, pasado el margen, revoca toda la familia
    @Override
    public Optional<ConsumedRefreshToken> consumeWithFamily(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Optional.empty();
        }
        String hash = sha256Hex(rawRefreshToken.strip());
        String ttlMs = String.valueOf(jwtProperties.refreshTokenTtl().toMillis());

        @SuppressWarnings("unchecked")
        List<String> result = redisTemplate.execute(
                CONSUME_SCRIPT,
                List.of(KEY_PREFIX + hash, USED_KEY_PREFIX + hash, GRACE_KEY_PREFIX + hash),
                ttlMs,
                KEY_PREFIX,
                FAMILY_KEY_PREFIX,
                REVOKED_FAMILY_PREFIX,
                String.valueOf(REUSE_GRACE.toMillis())
        );
        if (result == null || result.isEmpty()) {
            return Optional.empty();
        }

        String status = result.getFirst();
        if ("OK".equals(status) && result.size() >= 2 && result.get(1) != null) {
            return Optional.of(parseStoredValue(result.get(1)));
        }
        if ("REUSED".equals(status)) {
            log.warn("Reutilización detectada de refresh token ya rotado; familia de sesión revocada.");
        }
        return Optional.empty();
    }

    // revoke, borra el token activo, limpia la familia y deja lápida de revocación en un solo script Lua
    @Override
    public void revoke(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = sha256Hex(rawRefreshToken.strip());
        String ttlMs = String.valueOf(jwtProperties.refreshTokenTtl().toMillis());

        redisTemplate.execute(
                REVOKE_SCRIPT,
                List.of(KEY_PREFIX + hash),
                ttlMs,
                FAMILY_KEY_PREFIX,
                REVOKED_FAMILY_PREFIX
        );
    }

    // revokeAll, revoca de una vez todas las familias abiertas de un usuario
    @Override
    public void revokeAll(UUID userId) {
        Objects.requireNonNull(userId, "El identificador de usuario no puede ser nulo.");
        redisTemplate.execute(
                REVOKE_ALL_SCRIPT,
                List.of(USER_FAMILIES_PREFIX + userId),
                String.valueOf(jwtProperties.refreshTokenTtl().toMillis()),
                KEY_PREFIX,
                FAMILY_KEY_PREFIX,
                REVOKED_FAMILY_PREFIX
        );
    }

    private static ConsumedRefreshToken parseStoredValue(String storedValue) {
        int sep = storedValue.indexOf(VALUE_SEPARATOR);
        if (sep < 0) {
            return new ConsumedRefreshToken(UUID.fromString(storedValue), null);
        }
        return new ConsumedRefreshToken(
                UUID.fromString(storedValue.substring(0, sep)),
                storedValue.substring(sep + 1)
        );
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible en la JVM.", ex);
        }
    }

    private static DefaultRedisScript<Long> buildCreateScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                if redis.call('EXISTS', KEYS[3]) == 1 then
                    return 0
                end
                redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[3])
                redis.call('SET', KEYS[2], ARGV[2], 'PX', ARGV[3])
                redis.call('ZADD', KEYS[4], ARGV[5], ARGV[4])
                redis.call('ZREMRANGEBYSCORE', KEYS[4], '-inf', tonumber(ARGV[5]) - tonumber(ARGV[3]))
                redis.call('PEXPIRE', KEYS[4], ARGV[3])
                return 1
                """);
        return script;
    }

    private static DefaultRedisScript<Long> buildRevokeAllScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                local families = redis.call('ZRANGE', KEYS[1], 0, -1)
                for _, familyId in ipairs(families) do
                    local familyKey = ARGV[3] .. familyId
                    local activeHash = redis.call('GET', familyKey)
                    redis.call('DEL', familyKey)
                    if activeHash and #activeHash > 0 then
                        redis.call('DEL', ARGV[2] .. activeHash)
                    end
                    redis.call('SET', ARGV[4] .. familyId, '1', 'PX', ARGV[1])
                end
                redis.call('DEL', KEYS[1])
                return #families
                """);
        return script;
    }

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> buildConsumeScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local stored = redis.call('GET', KEYS[1])
                if stored then
                    redis.call('DEL', KEYS[1])
                    local sep = string.find(stored, '|', 1, true)
                    if sep then
                        local familyId = string.sub(stored, sep + 1)
                        if familyId and #familyId > 0 then
                            redis.call('SET', KEYS[2], familyId, 'PX', ARGV[1])
                            redis.call('SET', KEYS[3], '1', 'PX', ARGV[5])
                        end
                    end
                    return {'OK', stored}
                end

                if redis.call('EXISTS', KEYS[3]) == 1 then
                    return {'GRACE', ''}
                end

                local usedFamily = redis.call('GET', KEYS[2])
                if usedFamily and #usedFamily > 0 then
                    redis.call('SET', ARGV[4] .. usedFamily, '1', 'PX', ARGV[1])
                    local familyKey = ARGV[3] .. usedFamily
                    local activeHash = redis.call('GET', familyKey)
                    redis.call('DEL', familyKey)
                    if activeHash and #activeHash > 0 then
                        redis.call('DEL', ARGV[2] .. activeHash)
                    end
                    return {'REUSED', usedFamily}
                end

                return {'MISS', ''}
                """);
        return script;
    }

    private static DefaultRedisScript<Long> buildRevokeScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                local stored = redis.call('GET', KEYS[1])
                if not stored then
                    return 0
                end
                redis.call('DEL', KEYS[1])
                local sep = string.find(stored, '|', 1, true)
                if sep then
                    local familyId = string.sub(stored, sep + 1)
                    if familyId and #familyId > 0 then
                        redis.call('DEL', ARGV[2] .. familyId)
                        redis.call('SET', ARGV[3] .. familyId, '1', 'PX', ARGV[1])
                    end
                end
                return 1
                """);
        return script;
    }
}
