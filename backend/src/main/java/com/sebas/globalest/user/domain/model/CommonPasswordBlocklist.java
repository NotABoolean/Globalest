package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.user.domain.exception.WeakPasswordException;

import java.util.Locale;
import java.util.Set;

/**
 * Qué es: la lista de bloqueo local de contraseñas comunes o derivadas de la propia cuenta.
 *
 * <p>Para qué sirve: sigue la recomendación de NIST SP 800-63B-4 sin depender de ningún servicio
 * externo ni enviar datos de la contraseña fuera del servidor.
 *
 * <p>Por dentro: se ejecuta solo al registrarse (no en el constructor de {@link Password}) para no
 * impedir el login de cuentas antiguas ni tests básicos del objeto de valor.
 */
public final class CommonPasswordBlocklist {

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "12345678", "123456789", "1234567890", "87654321", "01234567", "00000000", "11111111",
            "password", "password1", "password12", "password123", "passw0rd", "p@ssw0rd",
            "qwerty12", "qwerty123", "qwertyui", "qwertyuiop", "asdfghjk", "zxcvbnm1",
            "abc12345", "abcdef12", "admin123", "administrator", "root1234", "letmein1",
            "welcome1", "iloveyou", "sunshine", "princess", "football", "monkey12",
            "contraseña", "contrasena", "clave123", "usuario1", "secreto1", "bienvenido",
            "globalest", "globalest1", "globalest123", "globalest2025", "globalest2026"
    );

    private CommonPasswordBlocklist() {
    }

    public static void ensureNotCompromised(Password rawPassword, String username, Email email) {
        String normalized = rawPassword.value().strip().toLowerCase(Locale.ROOT);
        if (COMMON_PASSWORDS.contains(normalized) || isSingleRepeatedChar(normalized)) {
            throw new WeakPasswordException(
                    "Esa contraseña es muy común o fácil de adivinar. Elige una frase más larga y única."
            );
        }
        if (username != null && !username.isBlank() && normalized.equals(username.strip().toLowerCase(Locale.ROOT))) {
            throw new WeakPasswordException("La contraseña no puede ser igual a tu nombre de usuario.");
        }
        if (email != null) {
            String fullEmail = email.value().toLowerCase(Locale.ROOT);
            int at = fullEmail.indexOf('@');
            String localPart = at > 0 ? fullEmail.substring(0, at) : fullEmail;
            if (normalized.equals(fullEmail) || normalized.equals(localPart)) {
                throw new WeakPasswordException("La contraseña no puede ser igual a tu correo electrónico.");
            }
        }
    }

    private static boolean isSingleRepeatedChar(String value) {
        if (value.isEmpty()) {
            return true;
        }
        char first = value.charAt(0);
        for (int i = 1; i < value.length(); i++) {
            if (value.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }
}
