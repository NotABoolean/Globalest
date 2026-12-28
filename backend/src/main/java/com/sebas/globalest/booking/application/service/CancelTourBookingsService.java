package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.port.out.TourBookingsPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

/**
 * Qué es: el servicio que cancela las reservas de las salidas que un autor acaba de cancelar.
 *
 * <p>Para qué sirve: nadie se queda con una reserva confirmada de una salida que no se va a hacer.
 *
 * <p>Por dentro: participa en la transacción que abre el módulo de tours, que decide qué salidas son.
 */
@Service
public class CancelTourBookingsService implements TourBookingsPort {

    private final BookingRepository bookingRepository;

    public CancelTourBookingsService(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    // cancelBookingsOf, se nutre de BookingRepository y Booking para enviar (void) a -> los servicios de tours (vía TourBookingsPort)
    @Override
    @Transactional
    public void cancelBookingsOf(
            Collection<UUID> occurrenceIds,
            CancellationReason reason,
            CancellationCategory category,
            Instant now
    ) {
        if (occurrenceIds.isEmpty()) {
            return;
        }
        for (Booking booking : bookingRepository.lockConfirmedByOccurrenceIds(occurrenceIds)) {
            booking.cancelByAuthor(reason, category, now);
            bookingRepository.save(booking);
        }
    }
}
