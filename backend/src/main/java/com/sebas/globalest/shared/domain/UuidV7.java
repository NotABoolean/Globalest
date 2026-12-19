package com.sebas.globalest.shared.domain; // o en user/domain/model

import java.math.BigInteger;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el generador de identificadores (ids) del proyecto.
 *
 * <p>Para qué sirve: crea ids únicos sin preguntar a la base de datos.
 *
 * <p>Por dentro: los primeros 48 bits son la hora actual y casi todo el resto es azar. Como empiezan
 * por la hora, los ids nuevos quedan ordenados y PostgreSQL los indexa mejor que los totalmente
 * aleatorios.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {}

    // generate, se nutre de Instant y SecureRandom para enviar (UUID) a -> User, Tour, GuestViewerSupport y NimbusAccessTokenIssuer
    public static UUID generate() {
        long timestamp = Instant.now().toEpochMilli();
        long randA = RANDOM.nextLong();
        long randB = RANDOM.nextLong();

        // 48 bits timestamp | 4 bits versión (0111 = 7) | 12 bits aleatorios
        long msb = (timestamp << 16) | (0x7L << 12) | (randA & 0x0FFFL);

        // 2 bits variante RFC (10) | 62 bits aleatorios
        long lsb = (randB & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;

        return new UUID(msb, lsb);
    }
}