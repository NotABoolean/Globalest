package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import jakarta.persistence.Column;
import jakarta.persistence.ColumnResult;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityResult;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.SqlResultSetMapping;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.SQLRestriction;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla tours.
 *
 * <p>Para qué sirve: le dice a Hibernate qué campo de Java va en qué columna.
 *
 * <p>Por dentro: @SqlResultSetMapping explica cómo leer la búsqueda por radio, que devuelve un tour
 * más una columna extra con la distancia. @SQLRestriction hace que los tours eliminados no existan para
 * Hibernate; en las consultas escritas a mano hay que poner esa condición.
 */
@Entity
@Table(
        name = "tours",
        indexes = {
                @Index(name = "idx_tours_author_id", columnList = "author_id")
        }
)
@SqlResultSetMapping(
        name = "TourWithDistanceMapping",
        entities = @EntityResult(entityClass = TourJpaEntity.class),
        columns = @ColumnResult(name = "distance_meters", type = Double.class)
)
@SQLRestriction("deleted_at IS NULL")
public class TourJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    @Column(nullable = false)
    // Número que sube en cada cambio. Si dos personas editan la misma fila a la vez, el segundo
    // guardado falla en lugar de borrar lo que hizo el primero.
    private Long version;

    // Solo está vacío en los tours retirados de una cuenta eliminada, que Hibernate no llega a leer.
    @Column(name = "author_id", updatable = false)
    private UUID authorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_role", nullable = false, length = 32)
    private AuthorRole authorRole;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "duration_seconds", nullable = false)
    private long durationSeconds;

    @Column(columnDefinition = "geometry(Point,4326)", nullable = false)
    private Point location;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean promoted;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TourJpaEntity() {
    }

    public TourJpaEntity(
            UUID id,
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String description,
            BigDecimal price,
            long durationSeconds,
            Point location,
            int capacity,
            boolean promoted,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.authorId = authorId;
        this.authorRole = authorRole;
        this.name = name;
        this.description = description;
        this.price = price;
        this.durationSeconds = durationSeconds;
        this.location = location;
        this.capacity = capacity;
        this.promoted = promoted;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public Long getVersion() {
        return version;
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

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public Point getLocation() {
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
        if (this == o) return true;
        if (!(o instanceof TourJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
