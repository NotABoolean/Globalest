package com.sebas.globalest.booking.infrastructure.adapter.out.persistence;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.out.BookingRepository;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class BookingPostgresAdapterIntegrationTest {

    private static final Instant BASE_NOW = Instant.parse("2026-12-17T14:00:00Z");

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Debe bloquear el tour con FOR UPDATE, guardar reserva, contar plazas confirmadas y cancelar liberando plazas")
    void shouldLockTourPersistBookingCountConfirmedSeatsAndCancel() {
        User author = saveUser("bk_author_1", "bk.author1@globalest.com", Role.COMPANY);
        User traveler = saveUser("bk_traveler_1", "bk.traveler1@globalest.com", Role.TRAVELER);
        Tour tour = saveTour(author.getId(), 99, new BigDecimal("20.00"));
        TourOccurrence occurrence = saveOccurrence(tour, 10);

        TourBookingTarget locked = bookingRepository.lockOccurrenceForBooking(occurrence.id()).orElseThrow();
        assertThat(locked.tourId()).isEqualTo(tour.getId());
        assertThat(locked.authorId()).isEqualTo(author.getId());
        assertThat(locked.capacity()).isEqualTo(10);
        assertThat(locked.unitPrice()).isEqualByComparingTo("20.00");
        assertThat(locked.departure().startsAt()).isEqualTo(occurrence.startsAt());

        Booking booking = Booking.create(locked, traveler.getId(), 2, 0, "idem-1", BASE_NOW);
        bookingRepository.save(booking);

        assertThat(bookingRepository.countConfirmedSeatsByOccurrenceId(occurrence.id())).isEqualTo(2);
        assertThat(tourRepository.countReservedSeatsByOccurrence(tour.getId()))
                .containsExactly(Map.entry(occurrence.id(), 2));

        booking.cancel(traveler.getId(), BASE_NOW.plusSeconds(60));
        bookingRepository.save(booking);

        assertThat(bookingRepository.countConfirmedSeatsByOccurrenceId(occurrence.id())).isZero();
        Booking reloaded = bookingRepository.findById(booking.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(reloaded.getDeparture()).isEqualTo(locked.departure());
        assertThat(tourRepository.countReservedSeatsByOccurrence(tour.getId())).isEmpty();
    }

    @Test
    @DisplayName("Debe encontrar por (userId, idempotencyKey) y lanzar IdempotencyConflictException en clave duplicada")
    void shouldFindByUserIdAndIdempotencyKeyAndRejectDuplicateKey() {
        User author = saveUser("bk_author_2", "bk.author2@globalest.com", Role.COMPANY);
        User traveler = saveUser("bk_traveler_2", "bk.traveler2@globalest.com", Role.TRAVELER);
        Tour tour = saveTour(author.getId(), 10, new BigDecimal("15.00"));
        TourOccurrence occurrence = saveOccurrence(tour, 10);
        TourBookingTarget target = bookingRepository.lockOccurrenceForBooking(occurrence.id()).orElseThrow();

        Booking first = Booking.create(target, traveler.getId(), 1, 0, "double-click-key", BASE_NOW);
        bookingRepository.save(first);

        Booking found = bookingRepository.findByUserIdAndIdempotencyKey(traveler.getId(), "double-click-key")
                .orElseThrow();
        assertThat(found.getId()).isEqualTo(first.getId());

        Booking duplicate = Booking.create(target, traveler.getId(), 1, 1, "double-click-key", BASE_NOW.plusSeconds(1));
        assertThatThrownBy(() -> bookingRepository.save(duplicate))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    @DisplayName("Debe listar reservas del usuario ordenadas por createdAt DESC respetando el límite")
    void shouldListBookingsOrderedByCreatedAtDescWithLimit() {
        User author = saveUser("bk_author_3", "bk.author3@globalest.com", Role.COMPANY);
        User traveler = saveUser("bk_traveler_3", "bk.traveler3@globalest.com", Role.TRAVELER);
        Tour tour = saveTour(author.getId(), 20, new BigDecimal("12.00"));
        TourOccurrence occurrence = saveOccurrence(tour, 20);
        TourBookingTarget target = bookingRepository.lockOccurrenceForBooking(occurrence.id()).orElseThrow();

        Booking oldest = bookingRepository.save(Booking.create(target, traveler.getId(), 1, 0, "k1", BASE_NOW));
        Booking middle = bookingRepository.save(Booking.create(target, traveler.getId(), 1, 1, "k2", BASE_NOW.plusSeconds(10)));
        Booking newest = bookingRepository.save(Booking.create(target, traveler.getId(), 1, 2, "k3", BASE_NOW.plusSeconds(20)));

        List<Booking> topTwo = bookingRepository.findByUserIdOrderByCreatedAtDesc(traveler.getId(), 2);

        assertThat(topTwo).extracting(Booking::getId)
                .containsExactly(newest.getId(), middle.getId())
                .doesNotContain(oldest.getId());
    }

    private User saveUser(String username, String email, Role role) {
        return userRepository.save(User.register(
                username,
                "Test",
                "User",
                null,
                new Email(email),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$fakehash"),
                role,
                role == Role.COMPANY ? "Test Company " + username : null,
                BASE_NOW
        ));
    }

    private TourOccurrence saveOccurrence(Tour tour, int capacity) {
        return tourRepository.saveOccurrence(TourOccurrence.create(
                tour.getId(),
                LocalDate.of(2027, 6, 1),
                LocalTime.of(10, 0),
                LocalTime.of(12, 0),
                capacity,
                ZoneId.of("Europe/Madrid"),
                BASE_NOW
        ));
    }

    private Tour saveTour(java.util.UUID authorId, int capacity, BigDecimal price) {
        return tourRepository.save(Tour.create(
                authorId,
                AuthorRole.COMPANY,
                "Tour Reserva Test",
                "Descripción",
                price,
                Duration.ofHours(2),
                new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790")),
                capacity,
                true,
                BASE_NOW
        ));
    }
}
