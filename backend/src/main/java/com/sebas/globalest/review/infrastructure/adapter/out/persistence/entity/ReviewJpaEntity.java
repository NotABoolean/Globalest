package com.sebas.globalest.review.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.review.domain.model.Review;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla reviews.
 *
 * <p>Para qué sirve: le dice a Hibernate qué campo de Java va en qué columna.
 *
 * <p>Por dentro: el id lo ponemos nosotros, así que Spring no puede saber si la reseña es nueva. isNew
 * se lo aclara y ahorra una consulta previa.
 */
@Entity
@Table(name = "reviews")
public class ReviewJpaEntity implements Persistable<UUID> {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tour_id", nullable = false, updatable = false)
    private UUID tourId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false)
    private int rating;

    @Column(length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private boolean isNew = true;

    protected ReviewJpaEntity() {
    }

    public ReviewJpaEntity(UUID id, UUID tourId, UUID userId, int rating, String comment, Instant createdAt) {
        this.id = id;
        this.tourId = tourId;
        this.userId = userId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public static ReviewJpaEntity fromDomain(Review review) {
        return new ReviewJpaEntity(
                review.id(),
                review.tourId(),
                review.userId(),
                review.rating(),
                review.comment(),
                review.createdAt()
        );
    }

    public Review toDomain() {
        return new Review(id, tourId, userId, rating, comment, createdAt);
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public UUID getTourId() {
        return tourId;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReviewJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
