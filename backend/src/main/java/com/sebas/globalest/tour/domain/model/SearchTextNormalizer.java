package com.sebas.globalest.tour.domain.model;

import java.text.Normalizer;
import java.util.Locale;

public final class SearchTextNormalizer {

    private SearchTextNormalizer() {
    }

    // normalize, se nutre de Normalizer.Form.NFD y Locale.ROOT para enviar (String) a -> Tour y TourSearchFilter
    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        return Normalizer.normalize(input.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    // containsUnsafeControlChars, se nutre de String para enviar (boolean) a -> Tour (endurecimiento frente a caracteres de control)
    public static boolean containsUnsafeControlChars(String input) {
        if (input == null) {
            return false;
        }
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if ((c < 0x20 && c != '\n' && c != '\r' && c != '\t') || c == 0x7F) {
                return true;
            }
        }
        return false;
    }
}
