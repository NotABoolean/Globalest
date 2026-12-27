package com.sebas.globalest.review.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T15:00:00Z");

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    @DisplayName("Debe aceptar puntuaciones válidas entre 1 y 5 y normalizar comentario")
    void shouldAcceptValidRatingsAndNormalizeComment(int rating) {
        UUID tourId = UuidV7.generate();
        UUID userId = UuidV7.generate();

        Review withComment = Review.create(tourId, userId, rating, "  Muy recomendable  ", FIXED_NOW);
        assertThat(withComment.rating()).isEqualTo(rating);
        assertThat(withComment.comment()).isEqualTo("Muy recomendable");

        Review blankComment = Review.create(tourId, userId, rating, "   ", FIXED_NOW);
        assertThat(blankComment.comment()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 6, 10})
    @DisplayName("Debe rechazar puntuaciones fuera del rango 1..5")
    void shouldRejectOutOfRangeRatings(int invalidRating) {
        assertThatThrownBy(() -> Review.create(
                UuidV7.generate(), UuidV7.generate(), invalidRating, "Comentario", FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Debe rechazar comentarios > 1000 caracteres y campos obligatorios nulos")
    void shouldRejectOversizedCommentAndNullFields() {
        UUID tourId = UuidV7.generate();
        UUID userId = UuidV7.generate();

        String tooLong = "c".repeat(Review.MAX_COMMENT_LENGTH + 1);
        assertThatThrownBy(() -> Review.create(tourId, userId, 5, tooLong, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Review.create(null, userId, 5, "Ok", FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Review.create(tourId, null, 5, "Ok", FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Review.create(tourId, userId, 5, "Ok", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
