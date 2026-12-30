package com.sebas.globalest.assistant.infrastructure.adapter.in.web;

import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.Recommendation;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.tour.domain.model.Tour;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: el controlador del asistente (/api/v1/assistant).
 *
 * <p>Para qué sirve: recibe la frase y devuelve hasta tres tours. Exige sesión, porque cada consulta puede
 * costar dinero. Con el asistente apagado, esta ruta no existe.
 */
@RestController
@RequestMapping("/api/v1/assistant")
@ConditionalOnProperty("globalest.assistant.enabled")
public class AssistantController {

    private final RecommendToursUseCase recommendTours;

    public AssistantController(RecommendToursUseCase recommendTours) {
        this.recommendTours = recommendTours;
    }

    @PostMapping("/recommendations")
    public AnswerDto recommend(@AuthenticationPrincipal Jwt jwt, @RequestBody WishDto request) {
        TravelerWish wish = TravelerWish.of(request.query(), request.language());
        return AnswerDto.from(recommendTours.recommend(userId(jwt), wish));
    }

    /**
     * Cuántas consultas le quedan hoy a quien pregunta.
     */
    @GetMapping("/usage")
    public UsageDto usage(@AuthenticationPrincipal Jwt jwt) {
        return new UsageDto(recommendTours.remainingToday(userId(jwt)));
    }

    // Spring Security ya ha comprobado el token, y siempre lo emitimos nosotros con un UUID.
    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    public record WishDto(String query, String language) {
    }

    public record UsageDto(int remainingToday) {
    }

    public record AnswerDto(Route route, int remainingToday, List<RecommendationDto> recommendations) {
        static AnswerDto from(AssistantAnswer answer) {
            return new AnswerDto(answer.route(), answer.remainingToday(),
                    answer.recommendations().stream().map(RecommendationDto::from).toList());
        }
    }

    public record RecommendationDto(TourDto tour, String reason, String quote) {
        static RecommendationDto from(Recommendation recommendation) {
            return new RecommendationDto(
                    TourDto.from(recommendation.tour()), recommendation.reason(), recommendation.quote());
        }
    }

    public record TourDto(UUID id, String name, BigDecimal price, long durationMinutes, List<String> imageUrls) {
        static TourDto from(Tour tour) {
            return new TourDto(
                    tour.getId(), tour.getName(), tour.getPrice(), tour.getDuration().toMinutes(), tour.getImageUrls());
        }
    }
}
