package com.sebas.globalest.user.domain.model;

import java.util.regex.Pattern;

public record Email(String value) {

    public static final String EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$";
    public static final Pattern PATTERN = Pattern.compile(EMAIL_REGEX);

    public Email {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("El formato del correo electrónico no es válido.");
        }
    }

    public static boolean isValid(String email) {
        return email != null && PATTERN.matcher(email).matches();
    }
}
