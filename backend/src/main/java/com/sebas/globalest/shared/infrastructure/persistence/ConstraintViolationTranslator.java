package com.sebas.globalest.shared.infrastructure.persistence;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Qué es: un traductor compartido de colisiones de restricciones de PostgreSQL.
 *
 * <p>Para qué sirve: evita repetir el mismo bucle de inspección de {@link ConstraintViolationException}
 * en cada adaptador de persistencia ({@code user}, {@code booking}, {@code review}).
 */
public final class ConstraintViolationTranslator {

    private ConstraintViolationTranslator() {
    }

    public static RuntimeException translate(
            DataIntegrityViolationException ex,
            Map<String, Supplier<RuntimeException>> mappings
    ) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof ConstraintViolationException cve && cve.getConstraintName() != null) {
                RuntimeException matched = match(cve.getConstraintName(), mappings);
                if (matched != null) {
                    return matched;
                }
            }
            current = current.getCause();
        }

        Throwable rootCause = ex.getMostSpecificCause();
        if (rootCause != null && rootCause.getMessage() != null) {
            RuntimeException matched = match(rootCause.getMessage(), mappings);
            if (matched != null) {
                return matched;
            }
        }
        return ex;
    }

    private static RuntimeException match(String text, Map<String, Supplier<RuntimeException>> mappings) {
        String normalized = text.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Supplier<RuntimeException>> entry : mappings.entrySet()) {
            if (normalized.contains(entry.getKey().toLowerCase(Locale.ROOT))) {
                return entry.getValue().get();
            }
        }
        return null;
    }
}
