package com.sebas.globalest.assistant.domain.model;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Qué es: lo que pide el viajero, con sus palabras.
 *
 * <p>Para qué sirve: es el guardarraíl de entrada. Lo que sale de aquí es lo único que ve la IA, así que
 * los correos, los teléfonos y los enlaces se cambian por «…».
 *
 * <p>Por dentro: un teléfono son nueve cifras o más. Así se conservan «2 horas» o una fecha. No detecta
 * nombres ni datos de salud: de eso avisa la pantalla.
 */
public record TravelerWish(String text, String language) {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 300;
    public static final Set<String> LANGUAGES = Set.of("es", "ca", "en", "it", "de");

    private static final Pattern CONTACT_DATA = Pattern.compile(
            "[^\\s@]+@[^\\s@]+\\.[^\\s@]+"
                    + "|(?:https?://|www\\.)\\S+"
                    + "|\\+?\\d(?:[\\s().-]?\\d){8,}",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");

    public TravelerWish {
        Objects.requireNonNull(text, "La frase es obligatoria.");
        Objects.requireNonNull(language, "El idioma es obligatorio.");
    }

    public static TravelerWish of(String raw, String language) {
        String text = raw == null ? "" : raw.strip();
        if (text.length() < MIN_LENGTH || text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Cuenta qué te apetece en una frase de 3 a 300 caracteres.");
        }
        if (language == null || !LANGUAGES.contains(language)) {
            throw new IllegalArgumentException("El idioma no está disponible.");
        }
        String safe = CONTACT_DATA.matcher(text).replaceAll("…");
        if (LETTER_OR_DIGIT.matcher(safe).results().count() < MIN_LENGTH) {
            throw new IllegalArgumentException("Cuenta qué te apetece, sin datos de contacto.");
        }
        return new TravelerWish(safe, language);
    }
}
