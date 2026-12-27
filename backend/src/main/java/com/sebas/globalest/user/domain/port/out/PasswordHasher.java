package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;

/**
 * Qué es: lo que el dominio necesita para proteger contraseñas.
 *
 * <p>Para qué sirve: permite cambiar de algoritmo sin tocar el registro ni el login.
 *
 * <p>Por dentro: la implementa Argon2PasswordHasher.
 */
public interface PasswordHasher {
    PasswordHash hash(Password rawPassword);
    boolean matches(String rawPassword, PasswordHash hash);
}
