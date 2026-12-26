package com.sebas.globalest.user.infrastructure.adapter.out.security;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.Semaphore;

/**
 * Qué es: la pieza que protege las contraseñas con el algoritmo Argon2.
 *
 * <p>Para qué sirve: si alguien robara la base de datos, no encontraría contraseñas, solo hashes.
 *
 * <p>Por dentro: un hash no se puede deshacer. Para comprobar una contraseña se repite el cálculo y se
 * compara el resultado. Argon2 es lento y gasta memoria a propósito, para que probar millones de
 * contraseñas salga caro.
 */
@Component
public class Argon2PasswordHasher implements PasswordHasher {

    private final PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    // Acota el pico simultáneo de RAM de Argon2id (16 slots × 16 MB ≈ 256 MB máx.) bajo ráfagas.
    private final Semaphore hashSlots = new Semaphore(16);

    // hash, se nutre de Password y Argon2PasswordEncoder para enviar (PasswordHash) a -> RegisterUserService y LoginService (vía PasswordHasher)
    @Override
    public PasswordHash hash(Password rawPassword) {
        Objects.requireNonNull(rawPassword, "La contraseña en claro no puede ser nula.");
        hashSlots.acquireUninterruptibly();
        try {
            return new PasswordHash(encoder.encode(rawPassword.value()));
        } finally {
            hashSlots.release();
        }
    }

    // matches, se nutre de String (rawPassword), PasswordHash y Argon2PasswordEncoder para enviar (boolean) a -> LoginService (vía PasswordHasher)
    @Override
    public boolean matches(String rawPassword, PasswordHash hash) {
        Objects.requireNonNull(rawPassword, "La contraseña en claro no puede ser nula.");
        Objects.requireNonNull(hash, "El hash de la contraseña no puede ser nulo.");
        hashSlots.acquireUninterruptibly();
        try {
            return encoder.matches(rawPassword, hash.value());
        } finally {
            hashSlots.release();
        }
    }
}
