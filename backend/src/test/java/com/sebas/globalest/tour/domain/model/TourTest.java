package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TourTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final GeoLocation MADRID = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

    @Test
    @DisplayName("TRAVELER puede crear un tour con precio >= 0, capacidad > 0 y promoted = false")
    void shouldAllowTravelerToCreateUnpromotedTour() {
        UUID authorId = UuidV7.generate();
        Tour tour = Tour.create(
                authorId,
                AuthorRole.TRAVELER,
                "  Ruta por el Madrid de los Austrias  ",
                "  Recorrido histórico a pie.  ",
                new BigDecimal("15.50"),
                Duration.ofHours(2),
                MADRID,
                12,
                false,
                FIXED_NOW
        );

        assertThat(tour.getId()).isNotNull();
        assertThat(tour.getAuthorId()).isEqualTo(authorId);
        assertThat(tour.getAuthorRole()).isEqualTo(AuthorRole.TRAVELER);
        assertThat(tour.getName()).isEqualTo("Ruta por el Madrid de los Austrias");
        assertThat(tour.getDescription()).isEqualTo("Recorrido histórico a pie.");
        assertThat(tour.getPrice()).isEqualByComparingTo("15.50");
        assertThat(tour.getDuration()).isEqualTo(Duration.ofHours(2));
        assertThat(tour.getLocation()).isEqualTo(MADRID);
        assertThat(tour.getCapacity()).isEqualTo(12);
        assertThat(tour.isPromoted()).isFalse();
        assertThat(tour.getCreatedAt()).isEqualTo(FIXED_NOW);
        assertThat(tour.getUpdatedAt()).isEqualTo(FIXED_NOW);
    }

    @Test
    @DisplayName("TRAVELER intentando crear un tour con promoted = true debe lanzar TourPromotionNotAllowedException")
    void shouldRejectPromotedTourForTraveler() {
        assertThatThrownBy(() -> Tour.create(
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                "Tour promocionado",
                "Intento no permitido",
                new BigDecimal("20.00"),
                Duration.ofHours(2),
                MADRID,
                10,
                true,
                FIXED_NOW
        )).isInstanceOf(TourPromotionNotAllowedException.class);
    }

    @Test
    @DisplayName("COMPANY puede crear tours con promoted = true o false y con precio 0 o positivo")
    void shouldAllowCompanyToCreatePromotedAndUnpromotedTours() {
        Tour promotedFree = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Free Tour Madrid",
                "Tour gratuito oficial",
                BigDecimal.ZERO,
                Duration.ofMinutes(90),
                MADRID,
                25,
                true,
                FIXED_NOW
        );
        Tour standardPaid = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Museo del Prado",
                "Visita guiada",
                new BigDecimal("35.00"),
                Duration.ofHours(3),
                MADRID,
                15,
                false,
                FIXED_NOW
        );

        assertThat(promotedFree.isPromoted()).isTrue();
        assertThat(promotedFree.getPrice()).isEqualByComparingTo("0");
        assertThat(standardPaid.isPromoted()).isFalse();
        assertThat(standardPaid.getPrice()).isEqualByComparingTo("35.00");
    }

    @ParameterizedTest(name = "Caso inválido: {0}")
    @MethodSource("invalidTourInputs")
    @DisplayName("Debe rechazar tours con invariantes inválidas")
    void shouldRejectInvalidTourInvariants(
            String description,
            UUID id,
            UUID authorId,
            AuthorRole authorRole,
            String name,
            String tourDescription,
            BigDecimal price,
            Duration duration,
            GeoLocation location,
            int capacity,
            Instant createdAt,
            Instant updatedAt
    ) {
        assertThatThrownBy(() -> new Tour(
                id,
                authorId,
                authorRole,
                name,
                tourDescription,
                price,
                duration,
                location,
                capacity,
                false,
                createdAt,
                updatedAt
        )).isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> invalidTourInputs() {
        UUID id = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        Duration twoHours = Duration.ofHours(2);
        BigDecimal ten = BigDecimal.TEN;

        return Stream.of(
                Arguments.of("id nulo", null, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("authorId nulo", id, null, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("authorRole nulo", id, authorId, null, "Tour", "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("price nulo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", null, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("duration nulo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, null, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("location nulo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, null, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("createdAt nulo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, 10, null, FIXED_NOW),
                Arguments.of("updatedAt nulo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, null),
                Arguments.of("nombre nulo", id, authorId, AuthorRole.COMPANY, null, "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("nombre vacío", id, authorId, AuthorRole.COMPANY, "   ", "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("nombre > 150 caracteres", id, authorId, AuthorRole.COMPANY, "a".repeat(151), "Desc", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("descripción nula", id, authorId, AuthorRole.COMPANY, "Tour", null, ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("descripción vacía", id, authorId, AuthorRole.COMPANY, "Tour", "   ", ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("descripción > 2000 caracteres", id, authorId, AuthorRole.COMPANY, "Tour", "a".repeat(2001), ten, twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("precio negativo", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", new BigDecimal("-0.01"), twoHours, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("duración cero", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, Duration.ZERO, MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("duración negativa", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, Duration.ofMinutes(-10), MADRID, 10, FIXED_NOW, FIXED_NOW),
                Arguments.of("capacidad cero", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, 0, FIXED_NOW, FIXED_NOW),
                Arguments.of("capacidad negativa", id, authorId, AuthorRole.COMPANY, "Tour", "Desc", ten, twoHours, MADRID, -5, FIXED_NOW, FIXED_NOW)
        );
    }

    @Test
    @DisplayName("equals y hashCode deben basarse estrictamente en id")
    void shouldCompareToursByIdOnly() {
        UUID sharedId = UuidV7.generate();
        Tour first = new Tour(
                sharedId,
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                "Tour A",
                "Desc A",
                BigDecimal.TEN,
                Duration.ofHours(1),
                MADRID,
                5,
                false,
                FIXED_NOW,
                FIXED_NOW
        );
        Tour second = new Tour(
                sharedId,
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour B",
                "Desc B",
                BigDecimal.ONE,
                Duration.ofHours(4),
                MADRID,
                20,
                true,
                FIXED_NOW.plusSeconds(60),
                FIXED_NOW.plusSeconds(60)
        );
        Tour different = Tour.create(
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                "Tour A",
                "Desc A",
                BigDecimal.TEN,
                Duration.ofHours(1),
                MADRID,
                5,
                false,
                FIXED_NOW
        );

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
        assertThat(first).isNotEqualTo(different);
    }

    @Test
    @DisplayName("Debe normalizar categories e imageUrls y rechazar valores inválidos")
    void shouldNormalizeAndValidateCategoriesAndImageUrls() {
        Tour tour = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Con Extras",
                "Descripción",
                BigDecimal.TEN,
                Duration.ofHours(2),
                MADRID,
                15,
                true,
                List.of("  Cultura  ", "cultura", "GASTRONOMIA"),
                List.of("  https://cdn.globalest.com/img1.jpg  "),
                FIXED_NOW
        );

        assertThat(tour.getCategories()).containsExactly("cultura", "gastronomia");
        assertThat(tour.getImageUrls()).containsExactly("https://cdn.globalest.com/img1.jpg");

        assertThatThrownBy(() -> Tour.create(
                UuidV7.generate(), AuthorRole.COMPANY, "Tour", "Desc", BigDecimal.TEN, Duration.ofHours(1),
                MADRID, 10, false, List.of("a", "b", "c", "d", "e", "f"), List.of(), FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> Tour.create(
                UuidV7.generate(), AuthorRole.COMPANY, "Tour", "Desc", BigDecimal.TEN, Duration.ofHours(1),
                MADRID, 10, false, List.of(), List.of("ftp://invalid.com/img.png"), FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Debe conservar el orden de las paradas, admitir 20 y rechazar 21")
    void shouldKeepStopOrderAndLimitStopsToTwenty() {
        var twenty = java.util.stream.IntStream.rangeClosed(1, 20)
                .mapToObj(i -> new TourStop("Parada " + i, null, MADRID))
                .toList();

        assertThat(tourWithStops(twenty).getStops()).containsExactlyElementsOf(twenty);
        assertThat(tourWithStops(null).getStops()).isEmpty();

        var twentyOne = new java.util.ArrayList<>(twenty);
        twentyOne.add(new TourStop("Parada 21", null, MADRID));
        assertThatThrownBy(() -> tourWithStops(twentyOne))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("20 paradas");
    }

    @Test
    @DisplayName("TourStop debe limpiar sus textos y rechazar datos inválidos")
    void shouldNormalizeAndValidateTourStop() {
        var stop = new TourStop("  Plaza Mayor ", "   ", MADRID);
        assertThat(stop.name()).isEqualTo("Plaza Mayor");
        assertThat(stop.description()).isNull();

        assertThatThrownBy(() -> new TourStop(" ", null, MADRID)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TourStop("a".repeat(151), null, MADRID)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TourStop("Sol", "a".repeat(1001), MADRID)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TourStop("Sol", null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Tour tourWithStops(List<TourStop> stops) {
        return Tour.create(
                UuidV7.generate(), AuthorRole.TRAVELER, "Tour", "Desc", BigDecimal.TEN, Duration.ofHours(1),
                MADRID, 10, false, List.of(), List.of(), stops, FIXED_NOW
        );
    }

    @Test
    @DisplayName("TourOccurrence debe validar capacidad > 0 y endTime > startTime")
    void shouldValidateTourOccurrence() {
        UUID tourId = UuidV7.generate();
        LocalDate date = LocalDate.of(2027, 6, 1);
        ZoneId MADRID_ZONE = ZoneId.of("Europe/Madrid");

        TourOccurrence valid = TourOccurrence.create(
                tourId, date, LocalTime.of(10, 0), LocalTime.of(12, 0), 15, MADRID_ZONE, FIXED_NOW
        );
        assertThat(valid.tourId()).isEqualTo(tourId);
        assertThat(valid.capacity()).isEqualTo(15);
        assertThat(valid.startsAt()).isEqualTo(Instant.parse("2027-06-01T08:00:00Z"));
        assertThatThrownBy(() -> TourOccurrence.create(
                tourId, date, LocalTime.of(10, 0), LocalTime.of(12, 0), 15, MADRID_ZONE, valid.startsAt()
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ya han pasado");

        assertThatThrownBy(() -> TourOccurrence.create(
                tourId, date, LocalTime.of(12, 0), LocalTime.of(12, 0), 10, MADRID_ZONE, FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TourOccurrence.create(
                tourId, date, LocalTime.of(12, 0), LocalTime.of(10, 0), 10, MADRID_ZONE, FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TourOccurrence.create(
                tourId, date, LocalTime.of(10, 0), LocalTime.of(12, 0), 0, MADRID_ZONE, FIXED_NOW
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
