package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Tour {

    public static final int MAX_NAME_LENGTH = 150;
    public static final int MAX_DESCRIPTION_LENGTH = 2000;

    private final UUID id;
    private final UUID authorId;
    private final AuthorRole authorRole;
    private String name;
    private String description;
    private BigDecimal price;
    private Duration duration;
    private GeoLocation location;
    private int capacity;
    private boolean promoted;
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
        if (id == null || authorId == null || authorRole == null || price == null
                || duration == null || location == null || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("Los campos obligatorios del tour no pueden ser nulos.");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del tour no puede ser nulo ni estar vacío.");
        }
        String normalizedName = name.strip();
        if (normalizedName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("El nombre del tour no puede superar los 150 caracteres.");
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
                now,
                now
        );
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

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
