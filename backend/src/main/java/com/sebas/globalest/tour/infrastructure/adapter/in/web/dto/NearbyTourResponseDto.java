package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourWithDistance;

/**
 * Qué es: el JSON de un tour con su distancia.
 *
 * <p>Para qué sirve: se usa en la búsqueda por cercanía.
 */
public record NearbyTourResponseDto(TourResponseDto tour, double distanceMeters) {
    // from, se nutre de TourWithDistance y TourResponseDto para enviar (NearbyTourResponseDto) a -> TourController
    public static NearbyTourResponseDto from(TourWithDistance item) {
        return from(item, null);
    }

    public static NearbyTourResponseDto from(TourWithDistance item, TourAuthor author) {
        return new NearbyTourResponseDto(TourResponseDto.from(item.tour(), author), item.distanceMeters());
    }
}
