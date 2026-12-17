package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourWithDistance;

public record NearbyTourResponseDto(TourResponseDto tour, double distanceMeters) {
    // from, se nutre de TourWithDistance y TourResponseDto para enviar (NearbyTourResponseDto) a -> TourController
    public static NearbyTourResponseDto from(TourWithDistance item) {
        return new NearbyTourResponseDto(TourResponseDto.from(item.tour()), item.distanceMeters());
    }
}
