package com.sebas.globalest.user.infrastructure.adapter.out.security;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class Argon2PasswordHasher implements PasswordHasher {

    private final PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    // hash, se nutre de Password y Argon2PasswordEncoder para enviar (PasswordHash) a -> RegisterUserService y LoginService (vía PasswordHasher)
    @Override
    public PasswordHash hash(Password rawPassword) {
        Objects.requireNonNull(rawPassword, "La contraseña en claro no puede ser nula.");
        return new PasswordHash(encoder.encode(rawPassword.value()));
    }

    // matches, se nutre de Password, PasswordHash y matchesRaw para enviar (boolean) a -> consumidores de PasswordHasher (verificado en Argon2PasswordHasherTest)
    @Override
    public boolean matches(Password rawPassword, PasswordHash hash) {
        Objects.requireNonNull(rawPassword, "La contraseña en claro no puede ser nula.");
        return matchesRaw(rawPassword.value(), hash);
    }

    // matchesRaw, se nutre de String (rawPassword), PasswordHash y Argon2PasswordEncoder para enviar (boolean) a -> LoginService y Argon2PasswordHasher.matches
    @Override
    public boolean matchesRaw(String rawPassword, PasswordHash hash) {
        Objects.requireNonNull(rawPassword, "La contraseña en claro no puede ser nula.");
        Objects.requireNonNull(hash, "El hash de la contraseña no puede ser nulo.");
        return encoder.matches(rawPassword, hash.value());
    }
}
