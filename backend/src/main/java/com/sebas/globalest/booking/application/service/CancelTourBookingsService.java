package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.tour.domain.port.out.TourBookingsPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el servicio que cancela las reservas de un tour que su autor acaba de eliminar.
 *
 * <p>Para qué sirve: nadie se queda con una reserva confirmada de un tour que ya no existe. Las salidas
 * que ya empezaron no se tocan: esas personas sí hicieron el tour.
 *
 * <p>Por dentro: participa en la transacción que abre DeleteTourService.
 */
@Service
public class CancelTourBookingsService implements TourBookingsPort {

    private final BookingRepository bookingRepository;

    public CancelTourBookingsService(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    // cancelUpcoming, se nutre de BookingRepository y Booking para enviar (void) a -> DeleteTourService (vía TourBookingsPort)
    @Override
    @Transactional
    public void cancelUpcoming(UUID tourId, Instant now) {
        for (Booking booking : bookingRepository.findConfirmedByTourId(tourId)) {
            if (booking.getDeparture().startsAt().isAfter(now)) {
                booking.cancelBecauseTourWasRemoved(now);
                bookingRepository.save(booking);
            }
        }
    }
}
