package com.sebas.globalest.user.domain.model;
import java.util.regex.Pattern;







public record Password(String value) {

    public static final String EMAIL_REGEX = "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{12}";
    public static final Pattern PATTERN = Pattern.compile(EMAIL_REGEX);

    public Password {
        if (value == null || value.length() < 8) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres.");
        }
        // Aquí podrías añadir más reglas: regex de mayúsculas, números, etc. Que cumplan con las
        //nuevas directivas de seguridad.
    }
}
