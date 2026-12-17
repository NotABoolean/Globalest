package com.sebas.globalest.tour.domain.exception;

public class TourPromotionNotAllowedException extends RuntimeException {
    public TourPromotionNotAllowedException() {
        super("Solo las cuentas de empresa pueden crear o marcar tours como promocionados.");
    }

    public TourPromotionNotAllowedException(String message) {
        super(message);
    }
}
