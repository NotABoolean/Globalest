package com.sebas.globalest.tour.application.event;

import com.sebas.globalest.tour.domain.model.Tour;

import java.util.Objects;

public record TourCreatedEvent(Tour tour) {
    public TourCreatedEvent {
        Objects.requireNonNull(tour, "El tour del evento no puede ser nulo.");
    }
}
