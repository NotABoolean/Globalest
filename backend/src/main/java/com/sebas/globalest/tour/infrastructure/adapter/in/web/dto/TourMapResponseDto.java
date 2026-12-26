package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourPin;
import com.sebas.globalest.tour.domain.model.TourPins;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: el JSON del mapa.
 *
 * <p>Para qué sirve: cada tour lleva los mismos nombres de campo que TourResponseDto, pero menos campos.
 * Así la aplicación usa la misma tarjeta para los dos.
 */
public record TourMapResponseDto(long total, List<Pin> tours) {

    public record Pin(
            UUID id,
            String name,
            BigDecimal price,
            long durationMinutes,
            BigDecimal latitude,
            BigDecimal longitude,
            int capacity,
            boolean promoted,
            List<String> categories,
            List<String> imageUrls
    ) {
        private static Pin from(TourPin pin) {
            return new Pin(
                    pin.id(), pin.name(), pin.price(), pin.duration().toMinutes(),
                    pin.location().latitude(), pin.location().longitude(),
                    pin.capacity(), pin.promoted(), pin.categories(),
                    pin.coverUrl() == null ? List.of() : List.of(pin.coverUrl())
            );
        }
    }

    // from, se nutre de TourPins para enviar (TourMapResponseDto) a -> TourController
    public static TourMapResponseDto from(TourPins found) {
        return new TourMapResponseDto(found.total(), found.pins().stream().map(Pin::from).toList());
    }
}
