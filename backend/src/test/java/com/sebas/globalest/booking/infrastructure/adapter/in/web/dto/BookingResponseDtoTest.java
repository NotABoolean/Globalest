package com.sebas.globalest.booking.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.booking.BookingTestData;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Cancellation;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BookingResponseDtoTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    private static BookingResponseDto cancelled(Cancellation cancellation) {
        UUID id = UuidV7.generate();
        return BookingResponseDto.from(new Booking(
                id, id, BookingTestData.departure(ZoneId.of("Europe/Madrid")), id, 1, BigDecimal.TEN,
                BookingStatus.CANCELLED, null, NOW, NOW, cancellation
        ));
    }

    @ParameterizedTest
    @CsvSource({
            "TRAVELER_CANCELLED,,         TRAVELER_CANCELLED",
            "DEPARTURE_CANCELLED,,        DEPARTURE_CANCELLED",
            "DEPARTURE_CANCELLED,WEATHER, FORCE_MAJEURE",
            "TOUR_WITHDRAWN,SAFETY,       FORCE_MAJEURE",
            "TOUR_WITHDRAWN,,             TOUR_UNAVAILABLE",
            "ACCOUNT_CLOSED,,             TOUR_UNAVAILABLE"
    })
    @DisplayName("El viajero ve el motivo, pero no si el autor retiró el tour o cerró la cuenta")
    void shouldHideWhetherTheAuthorLeft(CancellationReason reason, CancellationCategory category, String expected) {
        BookingResponseDto dto = cancelled(new Cancellation(NOW, reason, category));

        assertThat(dto.cancelReason()).hasToString(expected);
        assertThat(dto.cancelCategory()).isEqualTo(category);
        assertThat(dto.cancelledAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("Las reservas canceladas antes de guardar el motivo no lo inventan")
    void shouldLeaveOldCancellationsWithoutReason() {
        BookingResponseDto dto = cancelled(null);

        assertThat(dto.cancelReason()).isNull();
        assertThat(dto.cancelCategory()).isNull();
        assertThat(dto.cancelledAt()).isNull();
    }
}
