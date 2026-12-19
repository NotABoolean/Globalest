package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: una parada de un tour, es decir, un lugar por el que pasa la ruta.
 *
 * <p>Para qué sirve: garantiza que cada parada tiene nombre y un punto válido en el mapa. La
 * descripción es opcional.
 *
 * <p>Por dentro: no guarda su número de orden. El orden es el de la lista de Tour: la primera es la
 * parada 1, la segunda la 2, etc. Así no puede haber huecos ni números repetidos.
 */
public record TourStop(String name, String description, GeoLocation location) {

    public static final int MAX_NAME_LENGTH = 150;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;

    public TourStop {
        if (SearchTextNormalizer.containsUnsafeControlChars(name)
                || SearchTextNormalizer.containsUnsafeControlChars(description)) {
            throw new IllegalArgumentException("El texto contiene caracteres de control no permitidos.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre de la parada es obligatorio.");
        }
        name = name.strip();
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("El nombre de la parada no puede superar los 150 caracteres.");
        }
        description = (description == null || description.isBlank()) ? null : description.strip();
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("La descripción de la parada no puede superar los 1000 caracteres.");
        }
        if (location == null) {
            throw new IllegalArgumentException("La ubicación de la parada es obligatoria.");
        }
    }
}
