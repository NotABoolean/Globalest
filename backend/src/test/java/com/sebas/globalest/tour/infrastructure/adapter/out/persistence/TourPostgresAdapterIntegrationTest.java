package com.sebas.globalest.tour.infrastructure.adapter.out.persistence;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourStop;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class TourPostgresAdapterIntegrationTest {

    private static final GeoLocation SOL = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));
    private static final GeoLocation PLAZA_MAYOR = new GeoLocation(new BigDecimal("40.415511"), new BigDecimal("-3.707401"));
    private static final GeoLocation PRADO = new GeoLocation(new BigDecimal("40.413781"), new BigDecimal("-3.692127"));
    private static final GeoLocation RETIRO = new GeoLocation(new BigDecimal("40.417254"), new BigDecimal("-3.683623"));
    private static final GeoLocation BARCELONA = new GeoLocation(new BigDecimal("41.387400"), new BigDecimal("2.168600"));

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Debe persistir y recuperar un Tour con su coordenada PostGIS SRID 4326 intacta")
    void shouldPersistAndLoadTourWithPostGisPoint() {
        User company = saveUser("company_persist", "company.persist@globalest.com", Role.COMPANY);
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        Tour tour = Tour.create(
                company.getId(),
                AuthorRole.COMPANY,
                "Madrid Histórico",
                "Recorrido completo por el centro",
                new BigDecimal("19.95"),
                Duration.ofHours(2),
                SOL,
                18,
                true,
                now
        );

        Tour saved = tourRepository.save(tour);
        Tour loaded = tourRepository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getAuthorId()).isEqualTo(company.getId());
        assertThat(loaded.getAuthorRole()).isEqualTo(AuthorRole.COMPANY);
        assertThat(loaded.getName()).isEqualTo("Madrid Histórico");
        assertThat(loaded.getPrice()).isEqualByComparingTo("19.95");
        assertThat(loaded.getDuration()).isEqualTo(Duration.ofHours(2));
        assertThat(loaded.getLocation()).isEqualTo(SOL);
        assertThat(loaded.getCapacity()).isEqualTo(18);
        assertThat(loaded.isPromoted()).isTrue();
    }

    @Test
    @DisplayName("findWithinRadius debe filtrar por distancia exacta en metros y ordenar promoted DESC, distance ASC")
    void shouldFindToursWithinRadiusOrderedByPromotedFirstThenDistance() {
        User traveler = saveUser("traveler_geo", "traveler.geo@globalest.com", Role.TRAVELER);
        User company = saveUser("company_geo", "company.geo@globalest.com", Role.COMPANY);
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        Tour plazaMayorTour = tourRepository.save(Tour.create(
                traveler.getId(), AuthorRole.TRAVELER, "Plaza Mayor", "Paseo cercano",
                BigDecimal.ZERO, Duration.ofHours(1), PLAZA_MAYOR, 10, false, now
        ));
        Tour retiroPromotedTour = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Retiro Promocionado", "Tour oficial Retiro",
                new BigDecimal("25.00"), Duration.ofHours(2), RETIRO, 20, true, now
        ));
        Tour pradoTour = tourRepository.save(Tour.create(
                traveler.getId(), AuthorRole.TRAVELER, "Museo del Prado", "Alrededores del Prado",
                new BigDecimal("12.00"), Duration.ofMinutes(90), PRADO, 12, false, now
        ));
        Tour barcelonaTour = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Barcelona Sagrada", "Lejos de Madrid",
                new BigDecimal("30.00"), Duration.ofHours(3), BARCELONA, 15, true, now
        ));

        List<TourWithDistance> results = tourRepository.findWithinRadius(new GeoRadiusQuery(SOL, 3000.0), 10);

        assertThat(results).extracting(r -> r.tour().getId())
                .doesNotContain(barcelonaTour.getId())
                .containsExactly(retiroPromotedTour.getId(), plazaMayorTour.getId(), pradoTour.getId());

        assertThat(results.get(0).distanceMeters()).isBetween(1300.0, 2000.0);
        assertThat(results.get(1).distanceMeters()).isBetween(200.0, 600.0);
        assertThat(results.get(2).distanceMeters()).isBetween(900.0, 1400.0);
    }

    @Test
    @DisplayName("findWithinBoundingBox debe filtrar por envelope, priorizar promoted y respetar el límite")
    void shouldFindToursWithinBoundingBoxAndRespectLimit() {
        User traveler = saveUser("traveler_bbox", "traveler.bbox@globalest.com", Role.TRAVELER);
        User company = saveUser("company_bbox", "company.bbox@globalest.com", Role.COMPANY);
        Instant now = Instant.parse("2026-12-17T12:00:00Z");

        tourRepository.save(Tour.create(
                traveler.getId(), AuthorRole.TRAVELER, "Plaza Mayor", "Centro",
                BigDecimal.ZERO, Duration.ofHours(1), PLAZA_MAYOR, 10, false, now
        ));
        Tour retiroPromoted = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Retiro VIP", "Promocionado",
                new BigDecimal("25.00"), Duration.ofHours(2), RETIRO, 20, true, now
        ));
        tourRepository.save(Tour.create(
                traveler.getId(), AuthorRole.TRAVELER, "Prado", "Arte",
                new BigDecimal("10.00"), Duration.ofHours(1), PRADO, 8, false, now.plusSeconds(10)
        ));
        Tour barcelonaTour = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Barcelona", "Fuera de bbox",
                new BigDecimal("30.00"), Duration.ofHours(3), BARCELONA, 15, true, now
        ));

        var madridBox = new GeoBoundingBox(
                new BigDecimal("40.38"),
                new BigDecimal("-3.75"),
                new BigDecimal("40.45"),
                new BigDecimal("-3.65")
        );

        List<Tour> limited = tourRepository.findWithinBoundingBox(madridBox, 2);

        assertThat(limited).hasSize(2);
        assertThat(limited).extracting(Tour::getId).doesNotContain(barcelonaTour.getId());
        assertThat(limited.getFirst().getId()).isEqualTo(retiroPromoted.getId());
    }

    @Test
    @DisplayName("findPinsWithinBoundingBox debe traer portada, categorías y total en una consulta")
    void shouldFindPinsWithCoverCategoriesAndTotal() {
        User company = saveUser("company_pins", "company.pins@globalest.com", Role.COMPANY);
        Instant now = Instant.parse("2026-12-17T12:00:00Z");
        Tour promoted = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Retiro VIP", "Promocionado",
                new BigDecimal("25.00"), Duration.ofMinutes(90), RETIRO, 20, true,
                List.of("Naturaleza", "Cultura"),
                List.of("https://ejemplo.com/1.jpg", "https://ejemplo.com/2.jpg"), now
        ));
        Tour plain = tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Prado", "Arte",
                BigDecimal.ZERO, Duration.ofHours(1), PRADO, 8, false, now.plusSeconds(10)
        ));
        tourRepository.save(Tour.create(
                company.getId(), AuthorRole.COMPANY, "Barcelona", "Fuera",
                BigDecimal.ZERO, Duration.ofHours(1), BARCELONA, 8, false, now
        ));
        var madridBox = new GeoBoundingBox(
                new BigDecimal("40.38"), new BigDecimal("-3.75"),
                new BigDecimal("40.45"), new BigDecimal("-3.65")
        );

        TourPins all = tourRepository.findPinsWithinBoundingBox(madridBox, 10);
        assertThat(all.total()).isEqualTo(2);
        assertThat(all.pins()).extracting(pin -> pin.id()).containsExactly(promoted.getId(), plain.getId());
        var first = all.pins().getFirst();
        assertThat(first.coverUrl()).isEqualTo("https://ejemplo.com/1.jpg");
        assertThat(first.categories()).containsExactly("cultura", "naturaleza");
        assertThat(first.location()).isEqualTo(RETIRO);
        assertThat(first.duration()).isEqualTo(Duration.ofMinutes(90));
        assertThat(all.pins().getLast().coverUrl()).isNull();
        assertThat(all.pins().getLast().categories()).isEmpty();

        TourPins limited = tourRepository.findPinsWithinBoundingBox(madridBox, 1);
        assertThat(limited.pins()).hasSize(1);
        assertThat(limited.total()).isEqualTo(2);

        var world = new GeoBoundingBox(
                new BigDecimal("-90"), new BigDecimal("-180"), new BigDecimal("90"), new BigDecimal("180")
        );
        assertThat(tourRepository.findPinsWithinBoundingBox(world, 300).total()).isGreaterThanOrEqualTo(3);
    }

    @Test
    @DisplayName("Debe guardar las paradas numeradas desde 1 y encontrarlas en orden, también al volver a guardar")
    void shouldPersistStopsInOrder() {
        User traveler = saveUser("traveler_stops", "traveler.stops@globalest.com", Role.TRAVELER);
        Tour tour = tourRepository.save(tourWithStops(traveler, SOL, List.of(
                new TourStop("Plaza Mayor", "Historia", PLAZA_MAYOR),
                new TourStop("Prado", null, PRADO),
                new TourStop("Retiro", null, RETIRO)
        )));
        entityManager.clear();

        assertThat(tourRepository.findById(tour.getId()).orElseThrow().getStops()).containsExactly(
                new TourStop("Plaza Mayor", "Historia", PLAZA_MAYOR),
                new TourStop("Prado", null, PRADO),
                new TourStop("Retiro", null, RETIRO)
        );
        assertThat(entityManager.createNativeQuery(
                        "SELECT position FROM tour_stops WHERE tour_id = :id ORDER BY position")
                .setParameter("id", tour.getId()).getResultList())
                .isEqualTo(List.of(1, 2, 3));
    }

    @Test
    @DisplayName("Un tour debe aparecer una sola vez, con la distancia de su punto más cercano")
    void shouldFindTourOnceByItsClosestStop() {
        User traveler = saveUser("traveler_near", "traveler.near@globalest.com", Role.TRAVELER);
        // El encuentro está en Barcelona; tres paradas quedan cerca de Sol.
        Tour tour = tourRepository.save(tourWithStops(traveler, BARCELONA, List.of(
                new TourStop("Retiro", null, RETIRO),
                new TourStop("Plaza Mayor", null, PLAZA_MAYOR),
                new TourStop("Prado", null, PRADO)
        )));

        List<TourWithDistance> nearby = tourRepository.findWithinRadius(new GeoRadiusQuery(SOL, 3000.0), 10);
        assertThat(nearby).filteredOn(r -> r.tour().getId().equals(tour.getId())).singleElement()
                .satisfies(r -> {
                    assertThat(r.distanceMeters()).isBetween(200.0, 600.0); // Plaza Mayor
                    assertThat(r.tour().getStops()).hasSize(3);
                });

        var madridBox = new GeoBoundingBox(
                new BigDecimal("40.38"), new BigDecimal("-3.75"), new BigDecimal("40.45"), new BigDecimal("-3.65"));
        assertThat(tourRepository.findWithinBoundingBox(madridBox, 50))
                .filteredOn(t -> t.getId().equals(tour.getId())).hasSize(1);

        assertThat(tourRepository.findWithinRadius(new GeoRadiusQuery(
                new GeoLocation(new BigDecimal("37.3891"), new BigDecimal("-5.9845")), 3000.0), 10)) // Sevilla
                .noneMatch(r -> r.tour().getId().equals(tour.getId()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 21})
    @DisplayName("PostgreSQL debe rechazar posiciones fuera del 1 al 20")
    void shouldRejectPositionsOutOfRange(int position) {
        User traveler = saveUser("traveler_range", "traveler.range@globalest.com", Role.TRAVELER);
        Tour tour = tourRepository.save(tourWithStops(traveler, SOL, List.of()));

        assertThatThrownBy(() -> entityManager.createNativeQuery("""
                        INSERT INTO tour_stops (id, tour_id, position, name, location)
                        VALUES (gen_random_uuid(), :tourId, :position, 'X', ST_SetSRID(ST_MakePoint(0, 0), 4326))
                        """)
                .setParameter("tourId", tour.getId())
                .setParameter("position", position)
                .executeUpdate())
                .hasStackTraceContaining("chk_tour_stops_position");
    }

    private static Tour tourWithStops(User author, GeoLocation meetingPoint, List<TourStop> stops) {
        return Tour.create(
                author.getId(), AuthorRole.TRAVELER, "Ruta con paradas", "Varios lugares",
                BigDecimal.ZERO, Duration.ofHours(1), meetingPoint, 10, false,
                List.of(), List.of(), stops, Instant.parse("2026-12-17T12:00:00Z")
        );
    }

    private User saveUser(String username, String email, Role role) {
        User user = User.register(
                username,
                "Test",
                "User",
                null,
                new Email(email),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$fakehash"),
                role,
                role == Role.COMPANY ? "Test Company " + username : null,
                Instant.parse("2026-12-17T11:00:00Z")
        );
        return userRepository.save(user);
    }
}
