package com.sebas.globalest.assistant.domain.model;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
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

    private static final Pattern EMAIL_OR_LINK = Pattern.compile(
            "[^\\s@]+@[^\\s@]+\\.[^\\s@]+|" + SafeText.LINK, Pattern.CASE_INSENSITIVE);
    private static final Pattern MANY_DIGITS = Pattern.compile("\\+?\\(?\\d(?:[\\s().\\-/]{0,3}\\d){8,}");
    private static final Pattern DATE = Pattern.compile(
            "(?<![\\d/.\\-])(?:[0-3]?\\d[/.\\-][01]?\\d[/.\\-]\\d{2,4}|\\d{4}-[01]\\d-[0-3]\\d)(?![/.\\-]?\\d)");
    private static final Pattern NOT_A_DIGIT = Pattern.compile("\\D");
    private static final int PHONE_DIGITS = 9;
    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");

    public TravelerWish {
        Objects.requireNonNull(text, "La frase es obligatoria.");
        Objects.requireNonNull(language, "El idioma es obligatorio.");
    }

    public static TravelerWish of(String raw, String language) {
        String text = raw == null ? "" : SafeText.flatten(raw).strip();
        if (text.length() < MIN_LENGTH || text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Cuenta qué te apetece en una frase de 3 a 300 caracteres.");
        }
        if (language == null || !LANGUAGES.contains(language)) {
            throw new IllegalArgumentException("El idioma no está disponible.");
        }
        String safe = hidePhones(EMAIL_OR_LINK.matcher(text).replaceAll("…"));
        if (LETTER_OR_DIGIT.matcher(safe).results().count() < MIN_LENGTH) {
            throw new IllegalArgumentException("Cuenta qué te apetece, sin datos de contacto.");
        }
        return new TravelerWish(safe, language);
    }

    /**
     * Quita las series de nueve cifras o más. Dos fechas seguidas también lo son, así que las fechas no cuentan.
     */
    private static String hidePhones(String text) {
        return MANY_DIGITS.matcher(text).replaceAll(match -> {
            String withoutDates = DATE.matcher(match.group()).replaceAll("");
            boolean isPhone = NOT_A_DIGIT.matcher(withoutDates).replaceAll("").length() >= PHONE_DIGITS;
            return isPhone ? "…" : Matcher.quoteReplacement(match.group());
        });
    }
}
