package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Qué es: un tour publicado, con sus datos y sus reglas.
 *
 * <p>Para qué sirve: es imposible tener en memoria un tour incorrecto: sin nombre, con precio
 * negativo, sin plazas...
 *
 * <p>Por dentro: es Java puro. El constructor revisa cada regla y, si alguna falla, lanza un error y
 * el objeto no llega a existir.
 */
public class Tour {

    public static final int MAX_NAME_LENGTH = 150;
    public static final int MAX_DESCRIPTION_LENGTH = 2000;
    public static final int MAX_CATEGORIES = 5;
    public static final int MAX_CATEGORY_LENGTH = 60;
    public static final int MAX_IMAGES = 10;
    public static final int MAX_IMAGE_URL_LENGTH = 500;
    public static final int MAX_STOPS = 20;

    private final UUID id;
    private final UUID authorId;
    private final AuthorRole authorRole;
    private String name;
    private String description;
    private BigDecimal price;
    private Duration duration;
    // Lugar de encuentro. Los demás lugares por los que pasa la ruta están en stops.
    private GeoLocation location;
    private int capacity;
    private boolean promoted;
    private final List<String> categories;
    private final List<String> imageUrls;
    private final List<TourStop> stops;
    private final Instant createdAt;
    private Instant updatedAt;

    public Tour(
            UUID id,
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            boolean promoted,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, authorId, authorRole, name, description, price, duration,
                location, capacity, promoted, List.of(), List.of(), List.of(), createdAt, updatedAt
        );
    }

    public Tour(
            UUID id,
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
            List<TourStop> stops,
            Instant createdAt,
            Instant updatedAt
    ) {
        if (id == null || authorId == null || authorRole == null || price == null
                || duration == null || location == null || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("Los campos obligatorios del tour no pueden ser nulos.");
        }

        if (SearchTextNormalizer.containsUnsafeControlChars(name)) {
            throw new IllegalArgumentException("El texto contiene caracteres de control no permitidos.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del tour no puede ser nulo ni estar vacío.");
        }
        String normalizedName = name.strip();
        if (normalizedName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("El nombre del tour no puede superar los 150 caracteres.");
        }

        if (SearchTextNormalizer.containsUnsafeControlChars(description)) {
            throw new IllegalArgumentException("El texto contiene caracteres de control no permitidos.");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La descripción del tour no puede ser nula ni estar vacía.");
        }
        String normalizedDescription = description.strip();
        if (normalizedDescription.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("La descripción del tour no puede superar los 2000 caracteres.");
        }

        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio del tour no puede ser negativo.");
        }
        if (duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("La duración del tour debe ser positiva.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("La capacidad del tour debe ser mayor que cero.");
        }
        // Regla de negocio: un viajero puede publicar tours, pero no promocionarlos.
        if (promoted && authorRole != AuthorRole.COMPANY) {
            throw new TourPromotionNotAllowedException();
        }

        this.id = id;
        this.authorId = authorId;
        this.authorRole = authorRole;
        this.name = normalizedName;
        this.description = normalizedDescription;
        this.price = price;
        this.duration = duration;
        this.location = location;
        this.capacity = capacity;
        this.promoted = promoted;
        this.categories = normalizeCategories(categories);
        this.imageUrls = normalizeImageUrls(imageUrls);
        this.stops = validateStops(stops);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // create, se nutre de UuidV7, AuthorRole y GeoLocation para enviar (Tour) a -> CreateTourService
    public static Tour create(
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            boolean promoted,
            Instant now
    ) {
        return create(
                authorId, authorRole, name, description, price, duration,
                location, capacity, promoted, List.of(), List.of(), now
        );
    }

    public static Tour create(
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
            Instant now
    ) {
        return create(
                authorId, authorRole, name, description, price, duration,
                location, capacity, promoted, categories, imageUrls, List.of(), now
        );
    }

    /**
     * Crea un tour con paradas. El orden de la lista es el orden de la ruta.
     */
    public static Tour create(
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
            List<TourStop> stops,
            Instant now
    ) {
        return new Tour(
                UuidV7.generate(),
                authorId,
                authorRole,
                name,
                description,
                price,
                duration,
                location,
                capacity,
                promoted,
                categories,
                imageUrls,
                stops,
                now,
                now
        );
    }

    /**
     * Limpia las categorías: sin tildes, en minúsculas y sin repetidas. Así "Gastronomía" y
     * "gastronomia" son la misma. Se usa LinkedHashSet porque quita repetidos y conserva el orden.
     */
    private static List<String> normalizeCategories(List<String> rawCategories) {
        if (rawCategories == null || rawCategories.isEmpty()) {
            return List.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : rawCategories) {
            if (SearchTextNormalizer.containsUnsafeControlChars(raw)) {
                throw new IllegalArgumentException("El texto contiene caracteres de control no permitidos.");
            }
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("Las categorías del tour no pueden estar vacías.");
            }
            String slug = SearchTextNormalizer.normalize(raw);
            if (slug.isEmpty()) {
                throw new IllegalArgumentException("Las categorías del tour no pueden estar vacías.");
            }
            if (slug.length() > MAX_CATEGORY_LENGTH) {
                throw new IllegalArgumentException("Cada categoría debe tener entre 1 y 60 caracteres.");
            }
            normalized.add(slug);
        }
        if (normalized.size() > MAX_CATEGORIES) {
            throw new IllegalArgumentException("Un tour no puede tener más de 5 categorías.");
        }
        return List.copyOf(normalized);
    }

    /**
     * Revisa las direcciones de las imágenes. Solo acepta http y https, lo que deja fuera direcciones
     * peligrosas como las que empiezan por "javascript:".
     */
    private static List<String> normalizeImageUrls(List<String> rawImageUrls) {
        if (rawImageUrls == null || rawImageUrls.isEmpty()) {
            return List.of();
        }
        if (rawImageUrls.size() > MAX_IMAGES) {
            throw new IllegalArgumentException("Un tour no puede tener más de 10 imágenes.");
        }
        List<String> normalized = new ArrayList<>(rawImageUrls.size());
        for (String raw : rawImageUrls) {
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("Las URLs de imágenes no pueden estar vacías.");
            }
            String url = raw.strip();
            if (url.length() > MAX_IMAGE_URL_LENGTH) {
                throw new IllegalArgumentException("La URL de imagen no puede superar los 500 caracteres.");
            }
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                throw new IllegalArgumentException("Las URLs de imágenes deben empezar por http:// o https://.");
            }
            normalized.add(url);
        }
        return List.copyOf(normalized);
    }

    /**
     * Revisa las paradas: son opcionales, pero no puede haber más de 20. List.copyOf hace una copia
     * que nadie puede modificar desde fuera.
     */
    private static List<TourStop> validateStops(List<TourStop> rawStops) {
        if (rawStops == null || rawStops.isEmpty()) {
            return List.of();
        }
        if (rawStops.size() > MAX_STOPS) {
            throw new IllegalArgumentException("Un tour no puede tener más de 20 paradas.");
        }
        if (rawStops.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Las paradas del tour no pueden ser nulas.");
        }
        return List.copyOf(rawStops);
    }

    public UUID getId() {
        return id;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public AuthorRole getAuthorRole() {
        return authorRole;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Duration getDuration() {
        return duration;
    }

    public GeoLocation getLocation() {
        return location;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isPromoted() {
        return promoted;
    }

    public List<String> getCategories() {
        return categories;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public List<TourStop> getStops() {
        return stops;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Dos tours son el mismo si tienen el mismo id, aunque cambie su contenido.
     */
    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Tour tour)) return false;
        return Objects.equals(id, tour.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
