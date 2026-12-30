package com.sebas.globalest.assistant.domain.model;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Qué es: lo común a los guardarraíles que miran texto.
 *
 * <p>Para qué sirve: quita los disfraces antes de buscar. Un «％» ancho o un carácter invisible en medio de
 * «gratis» se leen igual, pero un filtro sencillo no los vería.
 */
final class SafeText {

    /**
     * Direcciones web, también sin «https». Sin ruta, solo terminaciones que no son palabras: así «mar.me
     * gusta», con el espacio olvidado, no parece una dirección.
     */
    static final String LINK = "(?:https?://|www\\.)\\S+"
            + "|\\b[\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)*\\.\\p{L}{2,}/\\S*"
            + "|\\b[\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)*\\.(?:com|net|org|info|cat|eu|io|app|shop|travel|tours|example)\\b";

    private static final Pattern INVISIBLE = Pattern.compile("\\p{Cf}+");

    private SafeText() {
    }

    static String flatten(String text) {
        return INVISIBLE.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC)).replaceAll("");
    }
}
