package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retirar un tour de principio a fin, con PostgreSQL de verdad.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WithdrawTourIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("Al eliminarlo desaparece de todas partes y sus reservas quedan canceladas, con el nombre del tour")
    void shouldDisappearEverywhereAndCancelItsBookings() throws Exception {
        String author = registerAndLogin("borra_autor");
        String traveler = registerAndLogin("borra_viajero");
        String tourId = createTour(author, "Tour que se retira");
        String departure = createDeparture(author, tourId);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);
        assertThat(send("GET", "/api/v1/tours/" + tourId, null, traveler).statusCode()).isEqualTo(200);

        assertThat(withdraw(null, tourId, null).statusCode()).isEqualTo(401);
        assertThat(withdraw(traveler, tourId, null).statusCode()).isEqualTo(403);
        assertThat(withdraw(author, tourId, null).statusCode()).isEqualTo(204);

        String box = "minLat=41&minLon=1&maxLat=42&maxLon=3";
        for (String path : List.of(
                "/api/v1/tours/map?" + box, "/api/v1/tours/bbox?" + box, "/api/v1/tours/search?q=retira",
                "/api/v1/tours/nearby?lat=41.4&lon=2.17", "/api/v1/tours/mine", "/api/v1/tours/history", "/sitemap.xml"
        )) {
            HttpResponse<String> response = send("GET", path, null, path.endsWith("mine") ? author : traveler);
            assertThat(response.statusCode()).as(path).isEqualTo(200);
            assertThat(response.body()).as(path).doesNotContain(tourId);
        }
        for (String path : List.of("", "/occurrences", "/reviews")) {
            assertThat(send("GET", "/api/v1/tours/" + tourId + path, null, null).statusCode()).as(path).isEqualTo(404);
        }

        JsonNode booking = json(send("GET", "/api/v1/bookings/me", null, traveler)).get(0);
        assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(booking.get("tourName").asString()).isEqualTo("Tour que se retira");
        assertThat(booking.get("tourRemoved").asBoolean()).isTrue();
        assertThat(booking.get("cancelReason").asString()).isEqualTo("TOUR_UNAVAILABLE");
        assertThat(booking.get("cancelledAt").isNull()).isFalse();

        assertThat(book(traveler, departure).statusCode()).isEqualTo(404);
        assertThat(withdraw(author, tourId, null).statusCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("Reservar justo mientras se elimina nunca deja una reserva confirmada")
    void shouldNeverLeaveAConfirmedBookingBehind() throws Exception {
        String author = registerAndLogin("carrera_autor");
        String traveler = registerAndLogin("carrera_viajero");
        for (int round = 0; round < 15; round++) {
            String tourId = createTour(author, "Tour en carrera " + round);
            String departure = createDeparture(author, tourId);
            var barrier = new CyclicBarrier(2);
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var booking = CompletableFuture.supplyAsync(() -> together(barrier, () -> book(traveler, departure)), executor);
                var removal = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> withdraw(author, tourId, null)), executor);
                assertThat(removal.join().statusCode()).isEqualTo(204);
                assertThat(booking.join().statusCode()).isIn(201, 404);
            }
        }
        for (JsonNode booking : json(send("GET", "/api/v1/bookings/me?limit=50", null, traveler))) {
            assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
        }
    }

    @Test
    @DisplayName("Con reservas esta semana hace falta causa mayor; sin ella el tour sigue publicado y reservable")
    void shouldRequireForceMajeureAtShortNotice() throws Exception {
        String author = registerAndLogin("retira_autor");
        String traveler = registerAndLogin("retira_viajero");
        String tourId = createTour(author, "Tour de esta semana");
        String departure = createDeparture(author, tourId, 3);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);

        HttpResponse<String> refused = withdraw(author, tourId, null);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(refused.body()).contains("FORCE_MAJEURE_REQUIRED");
        assertThat(send("GET", "/api/v1/tours/" + tourId, null, null).statusCode()).isEqualTo(200);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);

        assertThat(withdraw(author, tourId, "{\"category\": \"SAFETY\", \"note\": \"obras\"}").statusCode()).isEqualTo(204);
        for (JsonNode booking : json(send("GET", "/api/v1/bookings/me", null, traveler))) {
            assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
            assertThat(booking.get("cancelReason").asString()).isEqualTo("FORCE_MAJEURE");
            assertThat(booking.get("cancelCategory").asString()).isEqualTo("SAFETY");
        }
        assertThat(jdbc.queryForObject(
                "SELECT cancel_reason || ' ' || cancel_category || ' ' || cancel_note FROM tour_occurrences WHERE id = ?",
                String.class, UUID.fromString(departure)
        )).isEqualTo("TOUR_WITHDRAWN SAFETY obras");
    }

    @Test
    @DisplayName("Mientras alguien está haciendo el tour no se puede retirar, ni con causa mayor")
    void shouldWaitForADepartureInProgress() throws Exception {
        String author = registerAndLogin("marcha_autor");
        String traveler = registerAndLogin("en_marcha");
        String tourId = createTour(author, "Tour en marcha");
        String departure = createDeparture(author, tourId, 3);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);
        jdbc.update("""
                UPDATE tour_occurrences
                SET occurrence_date = ?, start_time = '00:00', end_time = '23:59:59', time_zone = 'UTC'
                WHERE id = ?
                """, LocalDate.now(ZoneOffset.UTC), UUID.fromString(departure));

        HttpResponse<String> refused = withdraw(author, tourId, "{\"category\": \"WEATHER\"}");

        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(refused.body()).contains("DEPARTURE_IN_PROGRESS");
    }

    @Test
    @DisplayName("Si un viajero cancela justo a la vez, el tour se retira igualmente")
    void shouldWithdrawWhileATravelerCancels() throws Exception {
        String author = registerAndLogin("vez_autor");
        String traveler = registerAndLogin("vez_viajero");
        for (int round = 0; round < 15; round++) {
            String tourId = createTour(author, "Tour a la vez " + round);
            String booking = json(book(traveler, createDeparture(author, tourId))).get("id").asString();
            var barrier = new CyclicBarrier(2);
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var cancel = CompletableFuture.supplyAsync(() -> together(barrier,
                        () -> send("POST", "/api/v1/bookings/" + booking + "/cancel", null, traveler)), executor);
                var removal = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> withdraw(author, tourId, null)), executor);
                assertThat(removal.join().statusCode()).as("ronda " + round).isEqualTo(204);
                assertThat(cancel.join().statusCode()).isIn(200, 409);
            }
        }
    }

    private HttpResponse<String> withdraw(String token, String tourId, String body) throws Exception {
        return send("POST", "/api/v1/tours/" + tourId + "/withdraw", body, token);
    }

    private interface Request {
        HttpResponse<String> run() throws Exception;
    }

    private static HttpResponse<String> together(CyclicBarrier barrier, Request request) {
        try {
            barrier.await();
            return request.run();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private HttpResponse<String> book(String token, String departure) throws Exception {
        return send("POST", "/api/v1/bookings", "{\"occurrenceId\": \"" + departure + "\", \"seats\": 1}", token);
    }

    private String createTour(String token, String name) throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/tours", """
                {
                  "name": "%s", "description": "Paseo de prueba", "price": 10, "durationMinutes": 60,
                  "latitude": 41.4, "longitude": 2.17, "capacity": 10, "promoted": false,
                  "categories": ["cultura"], "imageUrls": [],
                  "stops": [{"name": "Inicio", "latitude": 41.4, "longitude": 2.17}]
                }
                """.formatted(name), token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return json(response).get("id").asString();
    }

    private String createDeparture(String token, String tourId) throws Exception {
        return createDeparture(token, tourId, 30);
    }

    private String createDeparture(String token, String tourId, int daysAhead) throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/tours/" + tourId + "/occurrences", """
                {"date": "%s", "startTime": "10:00:00", "endTime": "12:00:00", "capacity": 10}
                """.formatted(LocalDate.now().plusDays(daysAhead)), token);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).get("id").asString();
    }

    private String registerAndLogin(String username) throws Exception {
        assertThat(send("POST", "/api/v1/users/register", """
                {
                  "username": "%1$s", "firstName": "Test", "lastName": "User",
                  "email": "%1$s@globalest.com", "password": "gato-negro-2026!", "role": "TRAVELER"
                }
                """.formatted(username), null).statusCode()).isEqualTo(201);
        return json(send("POST", "/api/v1/auth/login",
                "{\"identifier\": \"" + username + "\", \"password\": \"gato-negro-2026!\"}", null))
                .get("accessToken").asString();
    }

    private HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return jsonMapper.readTree(response.body());
    }
}
