package com.sebas.globalest.review.infrastructure.adapter.out.persistence;

import com.sebas.globalest.review.domain.exception.DuplicateReviewException;
import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.ReviewAuthor;
import com.sebas.globalest.review.domain.port.out.ReviewRepository;
import com.sebas.globalest.review.infrastructure.adapter.out.persistence.entity.ReviewJpaEntity;
import com.sebas.globalest.review.infrastructure.adapter.out.persistence.repository.SpringDataReviewRepository;
import com.sebas.globalest.shared.infrastructure.persistence.ConstraintViolationTranslator;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Qué es: la pieza que guarda y busca reseñas en PostgreSQL.
 *
 * <p>Para qué sirve: cumple lo que pide ReviewRepository, de modo que el dominio no sabe nada de la
 * base de datos.
 *
 * <p>Por dentro: si alguien opina dos veces, PostgreSQL lo rechaza (uk_reviews_tour_user) y aquí se
 * convierte en DuplicateReviewException.
 */
@Repository
public class ReviewPostgresAdapter implements ReviewRepository {

    private static final String UK_REVIEWS_TOUR_USER = "uk_reviews_tour_user";

    private final SpringDataReviewRepository springDataReviewRepository;
    private final EntityManager entityManager;

    public ReviewPostgresAdapter(
            SpringDataReviewRepository springDataReviewRepository,
            EntityManager entityManager
    ) {
        this.springDataReviewRepository = springDataReviewRepository;
        this.entityManager = entityManager;
    }

    @Override
    public boolean tourExists(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return !entityManager.createNativeQuery("SELECT 1 FROM tours WHERE id = :tourId AND deleted_at IS NULL")
                .setParameter("tourId", tourId)
                .getResultList()
                .isEmpty();
    }

    @Override
    public Optional<UUID> findTourAuthorId(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        List<?> rows = entityManager.createNativeQuery("SELECT author_id FROM tours WHERE id = :tourId AND deleted_at IS NULL")
                .setParameter("tourId", tourId)
                .getResultList();
        if (rows.isEmpty() || rows.getFirst() == null) {
            return Optional.empty();
        }
        return Optional.of((UUID) rows.getFirst());
    }

    @Override
    public Review save(Review review) {
        Objects.requireNonNull(review, "La reseña no puede ser nula.");
        try {
            return springDataReviewRepository.saveAndFlush(ReviewJpaEntity.fromDomain(review)).toDomain();
        } catch (DataIntegrityViolationException ex) {
            throw ConstraintViolationTranslator.translate(
                    ex,
                    Map.of(UK_REVIEWS_TOUR_USER, () -> new DuplicateReviewException(review.tourId()))
            );
        }
    }

    @Override
    public List<Review> findByTourIdOrderByCreatedAtDesc(UUID tourId, int limit) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return springDataReviewRepository.findByTourIdOrderByCreatedAtDesc(tourId, Limit.of(limit)).stream()
                .map(ReviewJpaEntity::toDomain)
                .toList();
    }

    @Override
    public double averageRatingByTourId(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return springDataReviewRepository.averageRatingByTourId(tourId);
    }

    @Override
    public long countByTourId(UUID tourId) {
        Objects.requireNonNull(tourId, "El id del tour no puede ser nulo.");
        return springDataReviewRepository.countByTourId(tourId);
    }

    @Override
    public Map<UUID, ReviewAuthor> findAuthorsByIds(Collection<UUID> userIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("SELECT id, username, photo FROM users WHERE id IN (:ids)")
                .setParameter("ids", userIds)
                .getResultList();
        return rows.stream().collect(Collectors.toMap(
                row -> (UUID) row[0],
                row -> new ReviewAuthor((String) row[1], (String) row[2])
        ));
    }
}
