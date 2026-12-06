package com.sebas.globalest.user.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

public record Email(String value) {

    public static final String EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,63}$";
    public static final Pattern PATTERN = Pattern.compile(EMAIL_REGEX);

    public Email {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El correo no puede ser nulo ni estar vacío");
        }

        value = sanitizeEmail(value);

        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("El formato del correo electrónico no es válido");
        }
    }

    public static boolean isValid(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        return PATTERN.matcher(sanitizeEmail(email)).matches();
    }

    public static String sanitizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}