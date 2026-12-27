package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.DepartureInProgressException;
import com.sebas.globalest.tour.domain.exception.ForceMajeureRequiredException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static com.sebas.globalest.tour.domain.model.AuthorCancellationPolicy.checkDeparture;
import static com.sebas.globalest.tour.domain.model.AuthorCancellationPolicy.checkWithdrawal;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthorCancellationPolicyTest {

    private static final LocalDate DAY = LocalDate.of(2027, 6, 1);
    private static final TourOccurrence DEPARTURE = departure(DAY);
    private static final Instant START = Instant.parse("2027-06-01T08:00:00Z");
    private static final Instant LIMIT = START.minus(Duration.ofHours(168));
    private static final ForceMajeure WEATHER = new ForceMajeure(CancellationCategory.WEATHER, null);

    private static TourOccurrence departure(LocalDate date) {
        return new TourOccurrence(
                UuidV7.generate(), UuidV7.generate(), date, LocalTime.of(10, 0), LocalTime.of(12, 0), 10,
                ZoneId.of("Europe/Madrid")
        );
    }

    private static TourOccurrenceAvailability reserved(LocalDate date, int seats) {
        return new TourOccurrenceAvailability(departure(date), seats);
    }

    @Test
    @DisplayName("Justo 7 días antes todavía se puede; un segundo después hace falta causa mayor")
    void shouldAllowUntilExactlySevenDaysBefore() {
        assertThatCode(() -> checkDeparture(DEPARTURE, 3, null, LIMIT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> checkDeparture(DEPARTURE, 3, null, LIMIT.plusSeconds(1)))
                .isInstanceOf(ForceMajeureRequiredException.class)
                .hasMessageContaining("3 plazas");
        assertThatCode(() -> checkDeparture(DEPARTURE, 3, WEATHER, START.minusSeconds(1))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Sin reservas se puede cancelar hasta que empieza")
    void shouldIgnoreTheNoticeWithoutBookings() {
        assertThatCode(() -> checkDeparture(DEPARTURE, 0, null, START.minusSeconds(1))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Una salida que ya ha empezado no se cancela, ni con causa mayor ni sin reservas")
    void shouldNeverCancelAStartedDeparture() {
        assertThatThrownBy(() -> checkDeparture(DEPARTURE, 0, WEATHER, START))
                .isInstanceOf(DepartureInProgressException.class);
    }

    @Test
    @DisplayName("Son 168 horas reales aunque el cambio de hora caiga en medio")
    void shouldCountRealHoursAcrossDaylightSaving() {
        // Madrid adelanta el reloj el 28 de marzo de 2027. Salida el 31 a las 10:00 (08:00 UTC).
        TourOccurrence afterDst = departure(LocalDate.of(2027, 3, 31));
        Instant sameClockTime = Instant.parse("2027-03-24T09:00:00Z"); // las 10:00 en Madrid

        assertThatThrownBy(() -> checkDeparture(afterDst, 1, null, sameClockTime))
                .isInstanceOf(ForceMajeureRequiredException.class);
        assertThatCode(() -> checkDeparture(afterDst, 1, null, sameClockTime.minusSeconds(3600)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Al retirar un tour cuentan las plazas reservadas de todas sus salidas de esta semana")
    void shouldAddUpTheSeatsWithinTheNotice() {
        Instant now = START.minus(Duration.ofDays(2));
        var departures = List.of(reserved(DAY, 3), reserved(DAY.plusDays(3), 2), reserved(DAY.plusDays(18), 4));

        assertThatThrownBy(() -> checkWithdrawal(departures, null, now))
                .isInstanceOf(ForceMajeureRequiredException.class)
                .hasMessageContaining("5 plazas");
        assertThatCode(() -> checkWithdrawal(departures, WEATHER, now)).doesNotThrowAnyException();
        assertThatCode(() -> checkWithdrawal(List.of(reserved(DAY, 0), reserved(DAY.plusDays(18), 4)), null, now))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Con gente haciendo el tour no se puede retirar; si ya terminó, o no hay nadie, sí")
    void shouldWaitForADepartureInProgress() {
        Instant middle = START.plus(Duration.ofHours(1));
        Instant end = START.plus(Duration.ofHours(2));

        assertThatThrownBy(() -> checkWithdrawal(List.of(reserved(DAY, 1)), WEATHER, middle))
                .isInstanceOf(DepartureInProgressException.class);
        assertThatThrownBy(() -> checkWithdrawal(List.of(reserved(DAY, 1)), null, START))
                .isInstanceOf(DepartureInProgressException.class);
        assertThatCode(() -> checkWithdrawal(List.of(reserved(DAY, 0)), null, middle)).doesNotThrowAnyException();
        assertThatCode(() -> checkWithdrawal(List.of(reserved(DAY, 1)), null, end)).doesNotThrowAnyException();
        assertThatCode(() -> checkWithdrawal(List.of(), null, middle)).doesNotThrowAnyException();
    }
}
