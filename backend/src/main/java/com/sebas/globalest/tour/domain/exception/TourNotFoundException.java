package com.sebas.globalest.tour.domain.exception;

import java.util.UUID;

public class TourNotFoundException extends RuntimeException {
    public TourNotFoundException(String message) {
        super(message);
    }

    public TourNotFoundException(UUID tourId) {
        super("No se encontró el tour con id: " + tourId);
    }
}
