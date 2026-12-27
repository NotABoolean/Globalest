package com.sebas.globalest.place.infrastructure.adapter.in.web;

import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.port.in.FindPlaceUseCase;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Qué es: el controlador que busca lugares por su nombre (/api/v1/places).
 *
 * <p>Para qué sirve: la aplicación pregunta aquí en vez de ir directamente al servicio de mapas. Así este
 * no ve quién busca, y el límite de peticiones se controla en un solo sitio. No exige sesión.
 */
@RestController
@RequestMapping("/api/v1/places")
public class PlaceController {

    private final FindPlaceUseCase findPlaceUseCase;

    public PlaceController(FindPlaceUseCase findPlaceUseCase) {
        this.findPlaceUseCase = findPlaceUseCase;
    }

    @GetMapping
    public ResponseEntity<PlaceResponseDto> find(
            @RequestParam String q,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        Place place = (acceptLanguage == null || acceptLanguage.isBlank())
                ? findPlaceUseCase.find(q)
                : findPlaceUseCase.find(q, acceptLanguage);
        return ResponseEntity.ok(PlaceResponseDto.from(place));
    }

    /**
     * El JSON que recibe el cliente.
     */
    public record PlaceResponseDto(String name, double lat, double lon, double radiusMeters) {
        static PlaceResponseDto from(Place place) {
            return new PlaceResponseDto(place.name(), place.latitude(), place.longitude(), place.radiusMeters());
        }
    }
}
