package com.sebas.globalest.user.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Qué es: un correo electrónico ya comprobado.
 *
 * <p>Para qué sirve: si un método recibe un Email, sabe que es válido y no necesita volver a
 * revisarlo.
 *
 * <p>Por dentro: al crearlo quita espacios de los extremos, lo pasa a minúsculas y comprueba el
 * formato. Por eso "Ana@Mail.com" y "ana@mail.com" cuentan como el mismo correo.
 */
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

    /**
     * Pregunta si un texto sería un correo válido, sin lanzar ningún error.
     */
    // isValid, se nutre de Email.PATTERN y Email.sanitizeEmail para enviar (boolean) a -> consumidores del dominio Email (utilidad pública de validación)
    public static boolean isValid(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        return PATTERN.matcher(sanitizeEmail(email)).matches();
    }

    /**
     * Quita los espacios de los extremos y pasa a minúsculas.
     */
    // sanitizeEmail, se nutre de String y Locale.ROOT para enviar (String) a -> Email (constructor compacto y Email.isValid)
    public static String sanitizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}