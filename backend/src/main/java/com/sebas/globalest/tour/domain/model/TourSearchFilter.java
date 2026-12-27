package com.sebas.globalest.tour.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Qué es: lo que el usuario escribió en el buscador, ya separado por tipos.
 *
 * <p>Para qué sirve: permite buscar al estilo de Google. Ejemplo: tapas "casco antiguo" -caro gastro*
 * cat:cultura user:ana.
 *
 * <p>Por dentro: parse trocea el texto y lo reparte en listas; matches comprueba si un tour las cumple
 * todas. No se usan expresiones regulares hechas con el texto del usuario a propósito: un texto
 * malicioso podría dejar el servidor bloqueado calculando.
 */
public record TourSearchFilter(
        List<String> requiredTerms,
        List<String> requiredPhrases,
        List<String> excludedTerms,
        List<String> excludedPhrases,
        List<List<String>> wildcardPatterns,
        List<String> categoryFilters,
        List<String> authorFilters
) {

    public static final int MAX_QUERY_LENGTH = 200;
    public static final int MAX_CATEGORY_LENGTH = 60;
    public static final int MAX_AUTHOR_LENGTH = 80;

    private static final TourSearchFilter EMPTY = new TourSearchFilter(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of()
    );

    public TourSearchFilter {
        requiredTerms = List.copyOf(Objects.requireNonNullElse(requiredTerms, List.of()));
        requiredPhrases = List.copyOf(Objects.requireNonNullElse(requiredPhrases, List.of()));
        excludedTerms = List.copyOf(Objects.requireNonNullElse(excludedTerms, List.of()));
        excludedPhrases = List.copyOf(Objects.requireNonNullElse(excludedPhrases, List.of()));
        wildcardPatterns = List.copyOf(Objects.requireNonNullElse(wildcardPatterns, List.of()));
        categoryFilters = List.copyOf(Objects.requireNonNullElse(categoryFilters, List.of()));
        authorFilters = List.copyOf(Objects.requireNonNullElse(authorFilters, List.of()));
    }

    public static TourSearchFilter empty() {
        return EMPTY;
    }

    /**
     * Convierte el texto del buscador en un filtro. Suma también la categoría y el autor si llegan en
     * campos aparte.
     */
    // parse, se nutre de SearchTextNormalizer para enviar (TourSearchFilter) a -> TourController y FindToursByRegionService
    public static TourSearchFilter parse(String rawQuery, String rawCategory, String rawAuthor) {
        if (rawQuery != null && rawQuery.length() > MAX_QUERY_LENGTH) {
            throw new IllegalArgumentException("La búsqueda no puede superar los 200 caracteres.");
        }
        if (rawCategory != null && rawCategory.length() > MAX_CATEGORY_LENGTH) {
            throw new IllegalArgumentException("El filtro de categoría no puede superar los 60 caracteres.");
        }
        if (rawAuthor != null && rawAuthor.length() > MAX_AUTHOR_LENGTH) {
            throw new IllegalArgumentException("El filtro de autor no puede superar los 80 caracteres.");
        }

        List<String> requiredTerms = new ArrayList<>();
        List<String> requiredPhrases = new ArrayList<>();
        List<String> excludedTerms = new ArrayList<>();
        List<String> excludedPhrases = new ArrayList<>();
        List<List<String>> wildcardPatterns = new ArrayList<>();
        List<String> categoryFilters = new ArrayList<>();
        List<String> authorFilters = new ArrayList<>();

        if (rawQuery != null && !rawQuery.isBlank()) {
            parseQueryTokens(
                    rawQuery,
                    requiredTerms,
                    requiredPhrases,
                    excludedTerms,
                    excludedPhrases,
                    wildcardPatterns,
                    categoryFilters,
                    authorFilters
            );
        }

        if (rawCategory != null && !rawCategory.isBlank()) {
            String normalizedCategory = SearchTextNormalizer.normalize(rawCategory);
            if (!normalizedCategory.isEmpty()) {
                categoryFilters.add(normalizedCategory);
            }
        }

        if (rawAuthor != null && !rawAuthor.isBlank()) {
            String trimmedAuthor = rawAuthor.strip();
            if (trimmedAuthor.startsWith("@")) {
                trimmedAuthor = trimmedAuthor.substring(1);
            }
            String normalizedAuthor = SearchTextNormalizer.normalize(trimmedAuthor);
            if (!normalizedAuthor.isEmpty()) {
                authorFilters.add(normalizedAuthor);
            }
        }

        return new TourSearchFilter(
                requiredTerms,
                requiredPhrases,
                excludedTerms,
                excludedPhrases,
                wildcardPatterns,
                categoryFilters,
                authorFilters
        );
    }

    public boolean isEmpty() {
        return requiredTerms.isEmpty()
                && requiredPhrases.isEmpty()
                && excludedTerms.isEmpty()
                && excludedPhrases.isEmpty()
                && wildcardPatterns.isEmpty()
                && categoryFilters.isEmpty()
                && authorFilters.isEmpty();
    }

    /**
     * Responde si un tour cumple el filtro. En cuanto una condición falla devuelve false y deja de
     * mirar.
     */
    // matches, se nutre de Tour, authorUsername y SearchTextNormalizer para enviar (boolean) a -> FindToursByRegionService
    public boolean matches(Tour tour, String authorUsername) {
        Objects.requireNonNull(tour, "El tour no puede ser nulo.");
        if (isEmpty()) {
            return true;
        }

        String normalizedAuthor = SearchTextNormalizer.normalize(authorUsername);
        for (String authorFilter : authorFilters) {
            if (normalizedAuthor.isEmpty() || !normalizedAuthor.contains(authorFilter)) {
                return false;
            }
        }

        for (String categoryFilter : categoryFilters) {
            boolean anyCategoryMatches = tour.getCategories().stream()
                    .map(SearchTextNormalizer::normalize)
                    .anyMatch(cat -> cat.contains(categoryFilter));
            if (!anyCategoryMatches) {
                return false;
            }
        }

        String searchableText = buildSearchableText(tour, normalizedAuthor);

        for (String phrase : requiredPhrases) {
            if (!searchableText.contains(phrase)) {
                return false;
            }
        }
        for (String phrase : excludedPhrases) {
            if (searchableText.contains(phrase)) {
                return false;
            }
        }
        for (String term : requiredTerms) {
            if (!searchableText.contains(term)) {
                return false;
            }
        }
        for (String term : excludedTerms) {
            if (searchableText.contains(term)) {
                return false;
            }
        }
        for (List<String> segments : wildcardPatterns) {
            if (!matchesWildcardSegments(searchableText, segments)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Recorre el texto de izquierda a derecha. Lo que va entre comillas se toma como frase exacta; el
     * resto se corta por espacios. Si falta la comilla de cierre, la frase llega hasta el final.
     */
    private static void parseQueryTokens(
            String rawQuery,
            List<String> requiredTerms,
            List<String> requiredPhrases,
            List<String> excludedTerms,
            List<String> excludedPhrases,
            List<List<String>> wildcardPatterns,
            List<String> categoryFilters,
            List<String> authorFilters
    ) {
        int len = rawQuery.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(rawQuery.charAt(i))) {
                i++;
            }
            if (i >= len) {
                break;
            }

            if (rawQuery.charAt(i) == '-' && i + 1 < len && rawQuery.charAt(i + 1) == '"') {
                int endQuote = rawQuery.indexOf('"', i + 2);
                int end = endQuote >= 0 ? endQuote : len;
                String phrase = SearchTextNormalizer.normalize(rawQuery.substring(i + 2, end));
                if (!phrase.isEmpty()) {
                    excludedPhrases.add(phrase);
                }
                i = endQuote >= 0 ? endQuote + 1 : len;
                continue;
            }

            if (rawQuery.charAt(i) == '"') {
                int endQuote = rawQuery.indexOf('"', i + 1);
                int end = endQuote >= 0 ? endQuote : len;
                String phrase = SearchTextNormalizer.normalize(rawQuery.substring(i + 1, end));
                if (!phrase.isEmpty()) {
                    requiredPhrases.add(phrase);
                }
                i = endQuote >= 0 ? endQuote + 1 : len;
                continue;
            }

            int start = i;
            while (i < len && !Character.isWhitespace(rawQuery.charAt(i))) {
                i++;
            }
            String token = rawQuery.substring(start, i);
            classifyToken(
                    token,
                    requiredTerms,
                    excludedTerms,
                    wildcardPatterns,
                    categoryFilters,
                    authorFilters
            );
        }
    }

    /**
     * Decide qué significa cada palabra según cómo empieza:
     *
     * <p>una arroba o user: busca por autor; cat:cultura, por categoría; -caro descarta los que la
     * contengan; gastro* usa el asterisco como comodín; cualquier otra palabra tiene que aparecer.
     */
    private static void classifyToken(
            String token,
            List<String> requiredTerms,
            List<String> excludedTerms,
            List<List<String>> wildcardPatterns,
            List<String> categoryFilters,
            List<String> authorFilters
    ) {
        if (token.startsWith("@") && token.length() > 1) {
            String normalizedAuthor = SearchTextNormalizer.normalize(token.substring(1));
            if (!normalizedAuthor.isEmpty()) {
                authorFilters.add(normalizedAuthor);
            }
            return;
        }

        if (token.length() > 5 && token.regionMatches(true, 0, "user:", 0, 5)) {
            String rawAuthor = token.substring(5);
            if (rawAuthor.startsWith("@")) {
                rawAuthor = rawAuthor.substring(1);
            }
            String normalizedAuthor = SearchTextNormalizer.normalize(rawAuthor);
            if (!normalizedAuthor.isEmpty()) {
                authorFilters.add(normalizedAuthor);
            }
            return;
        }

        if (token.length() > 4 && token.regionMatches(true, 0, "cat:", 0, 4)) {
            String normalizedCategory = SearchTextNormalizer.normalize(token.substring(4));
            if (!normalizedCategory.isEmpty()) {
                categoryFilters.add(normalizedCategory);
            }
            return;
        }

        if (token.startsWith("-") && token.length() > 1) {
            String normalizedExcluded = SearchTextNormalizer.normalize(token.substring(1));
            if (!normalizedExcluded.isEmpty()) {
                excludedTerms.add(normalizedExcluded);
            }
            return;
        }

        if (token.indexOf('*') >= 0) {
            List<String> segments = splitWildcardSegments(token);
            if (!segments.isEmpty()) {
                wildcardPatterns.add(segments);
            }
            return;
        }

        String normalizedTerm = SearchTextNormalizer.normalize(token);
        if (!normalizedTerm.isEmpty()) {
            requiredTerms.add(normalizedTerm);
        }
    }

    /**
     * Parte la palabra por los asteriscos: "cas*anti*" se convierte en "cas" y "anti".
     */
    private static List<String> splitWildcardSegments(String token) {
        List<String> segments = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < token.length(); i++) {
            if (token.charAt(i) == '*') {
                addNormalizedSegment(segments, token.substring(start, i));
                start = i + 1;
            }
        }
        addNormalizedSegment(segments, token.substring(start));
        return List.copyOf(segments);
    }

    private static void addNormalizedSegment(List<String> segments, String rawSegment) {
        String normalized = SearchTextNormalizer.normalize(rawSegment);
        if (!normalized.isEmpty()) {
            segments.add(normalized);
        }
    }

    /**
     * Comprueba que los trozos aparecen en ese orden. Cada uno se busca a partir de donde terminó el
     * anterior.
     */
    private static boolean matchesWildcardSegments(String searchableText, List<String> segments) {
        int fromIndex = 0;
        for (String segment : segments) {
            int found = searchableText.indexOf(segment, fromIndex);
            if (found < 0) {
                return false;
            }
            fromIndex = found + segment.length();
        }
        return true;
    }

    /**
     * Junta nombre, descripción, categorías, paradas y autor en un solo texto donde buscar.
     */
    private static String buildSearchableText(Tour tour, String normalizedAuthor) {
        var sb = new StringBuilder();
        sb.append(SearchTextNormalizer.normalize(tour.getName()));
        sb.append(' ').append(SearchTextNormalizer.normalize(tour.getDescription()));
        for (String category : tour.getCategories()) {
            sb.append(' ').append(SearchTextNormalizer.normalize(category));
        }
        for (TourStop stop : tour.getStops()) {
            sb.append(' ').append(SearchTextNormalizer.normalize(stop.name()));
        }
        if (!normalizedAuthor.isEmpty()) {
            sb.append(' ').append(normalizedAuthor);
        }
        return sb.toString();
    }
}
