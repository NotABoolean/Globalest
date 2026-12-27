package com.sebas.globalest.review.infrastructure.adapter.in.web;

import com.sebas.globalest.review.domain.model.Review;
import com.sebas.globalest.review.domain.port.in.ReviewUseCase;
import com.sebas.globalest.review.infrastructure.adapter.in.web.dto.CreateReviewRequestDto;
import com.sebas.globalest.review.infrastructure.adapter.in.web.dto.ReviewResponseDto;
import com.sebas.globalest.review.infrastructure.adapter.in.web.dto.TourReviewsResponseDto;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Qué es: el controlador de las reseñas de un tour (/api/v1/tours/{tourId}/reviews).
 *
 * <p>Para qué sirve: leer reseñas es público; publicarlas exige sesión.
 *
 * <p>Por dentro: el autor de la reseña sale del JWT, nunca del JSON recibido.
 */
@RestController
@RequestMapping("/api/v1/tours/{tourId}/reviews")
public class ReviewController {

    private final ReviewUseCase reviewUseCase;

    public ReviewController(ReviewUseCase reviewUseCase) {
        this.reviewUseCase = reviewUseCase;
    }

    @PostMapping
    public ResponseEntity<ReviewResponseDto> create(
            @PathVariable UUID tourId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReviewRequestDto request
    ) {
        UUID userId = extractUserId(jwt);
        Review created = reviewUseCase.create(tourId, userId, request.rating(), request.comment());
        return ResponseEntity
                .created(URI.create("/api/v1/tours/" + tourId + "/reviews"))
                .body(ReviewResponseDto.from(created));
    }

    @GetMapping
    public ResponseEntity<TourReviewsResponseDto> listByTour(
            @PathVariable UUID tourId,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(TourReviewsResponseDto.from(reviewUseCase.listByTour(tourId, limit)));
    }

    /**
     * Saca el id del usuario del JWT. Si falta o no es válido, responde 401.
     */
    private UUID extractUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new InvalidCredentialsException();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException _) {
            throw new InvalidCredentialsException();
        }
    }
}
