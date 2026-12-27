package com.sebas.globalest.booking.application.service;

import com.sebas.globalest.booking.BookingTestData;
import com.sebas.globalest.booking.domain.exception.BookingNotFoundException;
import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Cancellation;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.in.CreateBookingCommand;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.OccurrenceNotFoundException;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServicesTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T14:30:00Z");

    @Mock
    private BookingRepository bookingRepository;

    private CreateBookingService createBookingService;
    private CancelBookingService cancelBookingService;
    private GetMyBookingsService getMyBookingsService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        createBookingService = new CreateBookingService(bookingRepository, fixedClock);
        cancelBookingService = new CancelBookingService(bookingRepository, fixedClock);
        getMyBookingsService = new GetMyBookingsService(bookingRepository);
    }

    @Test
    @DisplayName("CreateBookingService debe bloquear la salida, contar plazas confirmadas y guardar la reserva")
    void shouldCreateBookingSuccessfully() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(tourId, authorId, 10, new BigDecimal("25.00"));
        UUID occurrenceId = target.departure().occurrenceId();

        when(bookingRepository.lockOccurrenceForBooking(occurrenceId)).thenReturn(Optional.of(target));
        when(bookingRepository.findByUserIdAndIdempotencyKey(userId, "idem-1")).thenReturn(Optional.empty());
        when(bookingRepository.countConfirmedSeatsByOccurrenceId(occurrenceId)).thenReturn(3);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking created = createBookingService.create(new CreateBookingCommand(occurrenceId, userId, 2, "  idem-1  "));

        assertThat(created.getTourId()).isEqualTo(tourId);
        assertThat(created.getUserId()).isEqualTo(userId);
        assertThat(created.getSeats()).isEqualTo(2);
        assertThat(created.getTotalPrice()).isEqualByComparingTo("50.00");
        assertThat(created.getIdempotencyKey()).isEqualTo("idem-1");
        assertThat(created.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(bookingRepository).save(created);
    }

    @Test
    @DisplayName("Reintento idempotente con mismo tourId y seats debe devolver reserva existente sin llamar a save")
    void shouldReplayExistingBookingOnIdempotentDoubleClick() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(tourId, authorId, 10, new BigDecimal("25.00"));
        UUID occurrenceId = target.departure().occurrenceId();
        Booking existing = Booking.create(target, userId, 2, 0, "idem-replay", FIXED_NOW.minusSeconds(5));

        when(bookingRepository.lockOccurrenceForBooking(occurrenceId)).thenReturn(Optional.of(target));
        when(bookingRepository.findByUserIdAndIdempotencyKey(userId, "idem-replay"))
                .thenReturn(Optional.of(existing));

        Booking replayed = createBookingService.create(new CreateBookingCommand(occurrenceId, userId, 2, "idem-replay"));

        assertThat(replayed).isSameAs(existing);
        verify(bookingRepository, never()).countConfirmedSeatsByOccurrenceId(any());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reutilizar Idempotency-Key con distintos seats o salida debe lanzar IdempotencyConflictException")
    void shouldThrowIdempotencyConflictWhenKeyReusedWithDifferentPayload() {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(tourId, authorId, 10, BigDecimal.TEN);
        UUID occurrenceId = target.departure().occurrenceId();
        // Otra salida del mismo tour: también es una reserva diferente.
        var otherTarget = BookingTestData.target(tourId, authorId, 10, BigDecimal.TEN);
        UUID otherOccurrenceId = otherTarget.departure().occurrenceId();
        Booking existing = Booking.create(target, userId, 2, 0, "shared-key", FIXED_NOW);

        when(bookingRepository.lockOccurrenceForBooking(occurrenceId)).thenReturn(Optional.of(target));
        when(bookingRepository.lockOccurrenceForBooking(otherOccurrenceId)).thenReturn(Optional.of(otherTarget));
        when(bookingRepository.findByUserIdAndIdempotencyKey(userId, "shared-key"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> createBookingService.create(new CreateBookingCommand(occurrenceId, userId, 4, "shared-key")))
                .isInstanceOf(IdempotencyConflictException.class);
        assertThatThrownBy(() -> createBookingService.create(new CreateBookingCommand(otherOccurrenceId, userId, 2, "shared-key")))
                .isInstanceOf(IdempotencyConflictException.class);

        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("CreateBookingService debe lanzar OccurrenceNotFoundException si la salida no existe")
    void shouldThrowTourNotFoundWhenTourDoesNotExist() {
        UUID occurrenceId = UuidV7.generate();
        when(bookingRepository.lockOccurrenceForBooking(occurrenceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> createBookingService.create(
                new CreateBookingCommand(occurrenceId, UuidV7.generate(), 1, null)
        )).isInstanceOf(OccurrenceNotFoundException.class);

        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("CancelBookingService debe cancelar reserva existente y propagar BookingNotFoundException si falta")
    void shouldCancelBookingAndThrowWhenMissing() {
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, userId, 2, 0, FIXED_NOW.minusSeconds(60));

        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        Booking cancelled = cancelBookingService.cancel(booking.getId(), userId);

        assertThat(cancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.getUpdatedAt()).isEqualTo(FIXED_NOW);
        verify(bookingRepository).save(booking);

        UUID missingId = UuidV7.generate();
        when(bookingRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cancelBookingService.cancel(missingId, userId))
                .isInstanceOf(BookingNotFoundException.class);
    }

    @Test
    @DisplayName("Al cancelar unas salidas se cancelan sus reservas, con el motivo; sin salidas no hace nada")
    void shouldCancelTheBookingsOfTheGivenDepartures() {
        var target = BookingTestData.target(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        List<UUID> departures = List.of(target.departure().occurrenceId());
        Booking booking = Booking.create(target, UuidV7.generate(), 2, 0, FIXED_NOW);
        when(bookingRepository.lockConfirmedByOccurrenceIds(departures)).thenReturn(List.of(booking));
        var service = new CancelTourBookingsService(bookingRepository);

        service.cancelBookingsOf(List.of(), CancellationReason.TOUR_WITHDRAWN, null, FIXED_NOW);
        verifyNoInteractions(bookingRepository);

        service.cancelBookingsOf(
                departures, CancellationReason.DEPARTURE_CANCELLED, CancellationCategory.WEATHER, FIXED_NOW
        );
        assertThat(booking.getCancellation()).isEqualTo(
                new Cancellation(FIXED_NOW, CancellationReason.DEPARTURE_CANCELLED, CancellationCategory.WEATHER)
        );
        verify(bookingRepository).save(booking);
    }

    @Test
    @DisplayName("GetMyBookingsService debe devolver reservas con límite válido y rechazar límites inválidos")
    void shouldReturnUserBookingsAndRejectInvalidLimits() {
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, userId, 1, 0, FIXED_NOW);
        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, 20)).thenReturn(List.of(booking));

        assertThat(getMyBookingsService.findByUser(userId, 20)).containsExactly(booking);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 51})
    @DisplayName("GetMyBookingsService debe rechazar límites fuera de 1..50")
    void shouldRejectInvalidMyBookingsLimits(int invalidLimit) {
        UUID userId = UuidV7.generate();

        assertThatThrownBy(() -> getMyBookingsService.findByUser(userId, invalidLimit))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bookingRepository);
    }
}
