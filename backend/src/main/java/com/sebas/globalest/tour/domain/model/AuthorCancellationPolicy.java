package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.tour.domain.exception.DepartureInProgressException;
import com.sebas.globalest.tour.domain.exception.ForceMajeureRequiredException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Qué es: la regla de cuándo puede cancelar quien organiza un tour.
 *
 * <p>Para qué sirve: quien ha reservado puede fiarse. Con menos de 7 días solo se le cancela por causa mayor.
 *
 * <p>Por dentro: solo cuentan las salidas con plazas reservadas, porque las vacías no perjudican a nadie. Los 7
 * días son 168 horas reales, también cuando hay un cambio de hora en medio. En todos los métodos, forceMajeure
 * es null si no se alega.
 */
public final class AuthorCancellationPolicy {

    public static final Duration NOTICE = Duration.ofDays(7);

    private AuthorCancellationPolicy() {
    }

    /**
     * Comprueba si se puede cancelar una salida suelta.
     */
    public static void checkDeparture(
            TourOccurrence departure,
            int reservedSeats,
            ForceMajeure forceMajeure,
            Instant now
    ) {
        if (!departure.startsAt().isAfter(now)) {
            throw new DepartureInProgressException();
        }
        requireNotice(isShortNotice(departure, now) ? reservedSeats : 0, forceMajeure);
    }

    /**
     * Comprueba si se puede retirar un tour con todas sus salidas. Las que ya terminaron no cuentan.
     */
    public static void checkWithdrawal(
            List<TourOccurrenceAvailability> departures,
            ForceMajeure forceMajeure,
            Instant now
    ) {
        int seatsAtShortNotice = 0;
        for (TourOccurrenceAvailability item : departures) {
            TourOccurrence departure = item.occurrence();
            if (item.reservedSeats() == 0 || !departure.endsAt().isAfter(now)) {
                continue;
            }
            if (!departure.startsAt().isAfter(now)) {
                throw new DepartureInProgressException();
            }
            if (isShortNotice(departure, now)) {
                seatsAtShortNotice += item.reservedSeats();
            }
        }
        requireNotice(seatsAtShortNotice, forceMajeure);
    }

    private static boolean isShortNotice(TourOccurrence departure, Instant now) {
        return now.isAfter(departure.startsAt().minus(NOTICE));
    }

    private static void requireNotice(int seatsAtShortNotice, ForceMajeure forceMajeure) {
        if (seatsAtShortNotice > 0 && forceMajeure == null) {
            throw new ForceMajeureRequiredException(seatsAtShortNotice);
        }
    }
}
