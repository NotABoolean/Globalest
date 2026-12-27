package com.sebas.globalest.review.application.service;

import com.sebas.globalest.review.domain.exception.SelfReviewNotAllowedException;
import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.model.ReviewAuthor;
import com.sebas.globalest.review.domain.model.TourReviewsSummary;
import com.sebas.globalest.review.domain.port.in.ReviewUseCase;
import com.sebas.globalest.review.domain.port.out.ReviewRepository;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio de reseñas.
 *
 * <p>Para qué sirve: publica opiniones y calcula la nota media de un tour.
 *
 * <p>Por dentro: comprueba que el tour exista y guarda. Que nadie opine dos veces del mismo tour lo
 * garantiza la base de datos.
 */
@Service
public class ReviewService implements ReviewUseCase {

    public static final int MAX_LIMIT = 50;

    private final ReviewRepository reviewRepository;
    private final Clock clock;

    public ReviewService(ReviewRepository reviewRepository, Clock clock) {
        this.reviewRepository = reviewRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Review create(UUID tourId, UUID userId, int rating, String comment) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        Objects.requireNonNull(userId, "El identificador del usuario es obligatorio.");

        UUID authorId = reviewRepository.findTourAuthorId(tourId)
                .orElseThrow(() -> new TourNotFoundException(tourId));
        // El autor no puede valorar su propio tour para evitar notas infladas artificialmente.
        if (authorId.equals(userId)) {
            throw new SelfReviewNotAllowedException();
        }

        Review review = Review.create(tourId, userId, rating, comment, Instant.now(clock));
        return reviewRepository.save(review);
    }

    @Override
    @Transactional(readOnly = true)
    public TourReviewsSummary listByTour(UUID tourId, int limit) {
        Objects.requireNonNull(tourId, "El identificador del tour es obligatorio.");
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite de reseñas debe estar entre 1 y 50.");
        }

        if (!reviewRepository.tourExists(tourId)) {
            throw new TourNotFoundException(tourId);
        }

        long total = reviewRepository.countByTourId(tourId);
        double avg = total == 0 ? 0.0 : reviewRepository.averageRatingByTourId(tourId);
        List<Review> reviews = total == 0
                ? List.of()
                : reviewRepository.findByTourIdOrderByCreatedAtDesc(tourId, limit);

        // Las reseñas de cuentas eliminadas no tienen autor.
        List<UUID> authorIds = reviews.stream().map(Review::userId).filter(Objects::nonNull).toList();
        Map<UUID, ReviewAuthor> authors = authorIds.isEmpty()
                ? Map.of()
                : reviewRepository.findAuthorsByIds(authorIds);

        return new TourReviewsSummary(avg, total, reviews, authors);
    }
}
