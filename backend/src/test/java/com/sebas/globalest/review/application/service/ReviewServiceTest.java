package com.sebas.globalest.review.application.service;

import com.sebas.globalest.review.domain.exception.SelfReviewNotAllowedException;
import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.port.out.ReviewRepository;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-20T12:00:00Z");

    @Mock
    private ReviewRepository reviewRepository;

    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(reviewRepository, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("El autor de un tour no puede publicar una reseña en su propio tour")
    void shouldRejectSelfReview() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        when(reviewRepository.findTourAuthorId(tourId)).thenReturn(Optional.of(authorId));

        assertThatThrownBy(() -> reviewService.create(tourId, authorId, 5, "Genial"))
                .isInstanceOf(SelfReviewNotAllowedException.class);

        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si el tour no existe debe lanzar TourNotFoundException")
    void shouldThrowWhenTourMissing() {
        UUID tourId = UuidV7.generate();
        UUID userId = UuidV7.generate();
        when(reviewRepository.findTourAuthorId(tourId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.create(tourId, userId, 4, "Bien"))
                .isInstanceOf(TourNotFoundException.class);
    }

    @Test
    @DisplayName("Un viajero distinto del autor puede publicar una reseña válida")
    void shouldSaveReviewForNonAuthor() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID travelerId = UuidV7.generate();
        when(reviewRepository.findTourAuthorId(tourId)).thenReturn(Optional.of(authorId));
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));

        Review saved = reviewService.create(tourId, travelerId, 5, "Muy bueno");

        assertThat(saved.tourId()).isEqualTo(tourId);
        assertThat(saved.userId()).isEqualTo(travelerId);
        assertThat(saved.rating()).isEqualTo(5);
    }
}
