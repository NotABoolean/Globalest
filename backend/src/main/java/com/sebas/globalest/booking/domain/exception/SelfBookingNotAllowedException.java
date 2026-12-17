package com.sebas.globalest.booking.domain.exception;

public class SelfBookingNotAllowedException extends RuntimeException {
    public SelfBookingNotAllowedException() {
        super("No puedes reservar plazas en tu propio tour.");
    }
}
