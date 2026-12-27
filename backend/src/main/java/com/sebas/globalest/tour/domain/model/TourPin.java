package com.sebas.globalest.tour.domain.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: lo justo de un tour para pintarlo en el mapa y en una tarjeta.
 *
 * <p>Para qué sirve: el mapa enseña cientos de tours a la vez. Sin descripción, paradas ni todas las
 * fotos, la respuesta pesa mucho menos y se resuelve con una sola consulta.
 */
public record TourPin(
        UUID id,
        String name,
        BigDecimal price,
        Duration duration,
        GeoLocation location,
        int capacity,
        boolean promoted,
        List<String> categories,
        String coverUrl
) {
    public TourPin {
        if (id == null || name == null || price == null || duration == null || location == null) {
            throw new IllegalArgumentException("Los campos obligatorios del pin no pueden ser nulos.");
        }
        categories = categories == null ? List.of() : List.copyOf(categories);
    }

    public static TourPin from(Tour tour) {
        return new TourPin(
                tour.getId(), tour.getName(), tour.getPrice(), tour.getDuration(), tour.getLocation(),
                tour.getCapacity(), tour.isPromoted(), tour.getCategories(),
                tour.getImageUrls().isEmpty() ? null : tour.getImageUrls().getFirst()
        );
    }
}
