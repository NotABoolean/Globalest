package com.sebas.globalest.booking;

import com.sebas.globalest.booking.domain.model.Departure;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.shared.domain.UuidV7;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Datos de ejemplo para las pruebas de reservas: una salida el 1 de junio de 2027 de 10:00 a 12:00.
 */
public final class BookingTestData {

    private BookingTestData() {
    }

    public static Departure departure(ZoneId zone) {
        return new Departure(
                UuidV7.generate(), LocalDate.of(2027, 6, 1), LocalTime.of(10, 0), LocalTime.of(12, 0), zone
        );
    }

    public static TourBookingTarget target(UUID tourId, UUID authorId, int capacity, BigDecimal unitPrice) {
        return new TourBookingTarget(tourId, authorId, capacity, unitPrice, departure(ZoneId.of("Europe/Madrid")));
    }
}
