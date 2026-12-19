package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.TourStop;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: la "hoja de datos" que viaja del controlador al servicio para crear un tour.
 *
 * <p>Para qué sirve: el autor y su rol salen del JWT, no del formulario, para que nadie publique en
 * nombre de otro.
 */
public record CreateTourCommand(
        UUID authorId,
        AuthorRole authorRole,
        String name,
        String description,
        BigDecimal price,
        Duration duration,
        GeoLocation location,
        int capacity,
        boolean promoted,
        List<String> categories,
        List<String> imageUrls,
        List<TourStop> stops
) {
    /** Versión sin paradas. */
    public CreateTourCommand(
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            boolean promoted,
            List<String> categories,
            List<String> imageUrls
    ) {
        this(authorId, authorRole, name, description, price, duration, location, capacity, promoted,
                categories, imageUrls, List.of());
    }

    public CreateTourCommand(
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            boolean promoted
    ) {
        this(authorId, authorRole, name, description, price, duration, location, capacity, promoted, List.of(), List.of());
    }
}
