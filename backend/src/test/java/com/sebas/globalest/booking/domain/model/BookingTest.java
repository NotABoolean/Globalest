package com.sebas.globalest.booking.domain.model;

import com.sebas.globalest.booking.domain.exception.BookingCancellationNotAllowedException;
import com.sebas.globalest.booking.domain.exception.InsufficientCapacityException;
import com.sebas.globalest.booking.domain.exception.SelfBookingNotAllowedException;
import com.sebas.globalest.shared.domain.UuidV7;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T14:00:00Z");

    @Test
    @DisplayName("Reserva válida debe calcular totalPrice = unitPrice * seats, asignar estado CONFIRMED y UuidV7")
    void shouldCreateBookingWithComputedTotalPriceAndConfirmedStatus() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID travelerId = UuidV7.generate();
        var target = new TourBookingTarget(tourId, authorId, 10, new BigDecimal("19.50"));

        Booking booking = Booking.create(target, travelerId, 3, 2, FIXED_NOW);

        assertThat(booking.getId()).isNotNull();
        assertThat(booking.getTourId()).isEqualTo(tourId);
        assertThat(booking.getUserId()).isEqualTo(travelerId);
        assertThat(booking.getSeats()).isEqualTo(3);
        assertThat(booking.getTotalPrice()).isEqualByComparingTo("58.50");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.getCreatedAt()).isEqualTo(FIXED_NOW);
        assertThat(booking.getUpdatedAt()).isEqualTo(FIXED_NOW);
    }

    @Test
    @DisplayName("Debe permitir reservar exactamente las plazas restantes y rechazar si se excede la capacidad")
    void shouldAllowExactRemainingCapacityAndRejectOverbooking() {
        UUID tourId = UuidV7.generate();
        var target = new TourBookingTarget(tourId, UuidV7.generate(), 10, BigDecimal.TEN);
        UUID travelerId = UuidV7.generate();

        Booking exactFit = Booking.create(target, travelerId, 4, 6, FIXED_NOW);
        assertThat(exactFit.getSeats()).isEqualTo(4);

        assertThatThrownBy(() -> Booking.create(target, travelerId, 5, 6, FIXED_NOW))
                .isInstanceOf(InsufficientCapacityException.class)
                .hasMessageContaining("disponibles: 4, solicitadas: 5");
    }

    @Test
    @DisplayName("Reservar en tu propio tour debe lanzar SelfBookingNotAllowedException")
    void shouldRejectSelfBooking() {
        UUID authorId = UuidV7.generate();
        var target = new TourBookingTarget(UuidV7.generate(), authorId, 10, BigDecimal.TEN);

        assertThatThrownBy(() -> Booking.create(target, authorId, 1, 0, FIXED_NOW))
                .isInstanceOf(SelfBookingNotAllowedException.class);
    }

    @Test
    @DisplayName("El titular puede cancelar una reserva confirmada actualizando status y updatedAt")
    void shouldAllowOwnerToCancelConfirmedBooking() {
        UUID travelerId = UuidV7.generate();
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, travelerId, 2, 0, FIXED_NOW);

        Instant cancelTime = FIXED_NOW.plusSeconds(300);
        booking.cancel(travelerId, cancelTime);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getUpdatedAt()).isEqualTo(cancelTime);
    }

    @Test
    @DisplayName("Cancelar una reserva de otro usuario debe lanzar BookingCancellationNotAllowedException")
    void shouldRejectCancellationByNonOwner() {
        UUID travelerId = UuidV7.generate();
        UUID otherUserId = UuidV7.generate();
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, travelerId, 2, 0, FIXED_NOW);

        assertThatThrownBy(() -> booking.cancel(otherUserId, FIXED_NOW.plusSeconds(60)))
                .isInstanceOf(BookingCancellationNotAllowedException.class);
    }

    @Test
    @DisplayName("Cancelar una reserva ya cancelada debe lanzar BookingCancellationNotAllowedException")
    void shouldRejectDoubleCancellation() {
        UUID travelerId = UuidV7.generate();
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, travelerId, 2, 0, FIXED_NOW);
        booking.cancel(travelerId, FIXED_NOW.plusSeconds(60));

        assertThatThrownBy(() -> booking.cancel(travelerId, FIXED_NOW.plusSeconds(120)))
                .isInstanceOf(BookingCancellationNotAllowedException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -5})
    @DisplayName("Debe rechazar número de plazas <= 0")
    void shouldRejectNonPositiveSeats(int invalidSeats) {
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);

        assertThatThrownBy(() -> Booking.create(target, UuidV7.generate(), invalidSeats, 0, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Debe rechazar plazas ya reservadas negativas y campos obligatorios nulos")
    void shouldRejectNegativeAlreadyReservedSeatsAndNullFields() {
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        UUID userId = UuidV7.generate();

        assertThatThrownBy(() -> Booking.create(target, userId, 1, -1, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Booking.create(null, userId, 1, 0, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Booking.create(target, null, 1, 0, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Booking.create(target, userId, 1, 0, null))
                .isInstanceOf(IllegalArgumentException.class);

        Booking booking = Booking.create(target, userId, 1, 0, FIXED_NOW);
        assertThatThrownBy(() -> booking.cancel(null, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> booking.cancel(userId, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Debe normalizar idempotencyKey (strip / blank->null) y rechazar claves > 128 caracteres")
    void shouldNormalizeIdempotencyKeyAndRejectOverlongKey() {
        var target = new TourBookingTarget(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        UUID userId = UuidV7.generate();

        Booking withSpaces = Booking.create(target, userId, 1, 0, "  req-123  ", FIXED_NOW);
        assertThat(withSpaces.getIdempotencyKey()).isEqualTo("req-123");

        Booking blankKey = Booking.create(target, userId, 1, 0, "   ", FIXED_NOW);
        assertThat(blankKey.getIdempotencyKey()).isNull();

        String tooLong = "k".repeat(Booking.MAX_IDEMPOTENCY_KEY_LENGTH + 1);
        assertThatThrownBy(() -> Booking.create(target, userId, 1, 0, tooLong, FIXED_NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
