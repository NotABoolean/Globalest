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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cancelar una salida de principio a fin, con PostgreSQL de verdad.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CancelDepartureIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("Con más de 7 días el autor la cancela sin dar motivo, y después puede volver a crearla")
    void shouldCancelWithNotice() throws Exception {
        String author = registerAndLogin("salida_autor");
        String traveler = registerAndLogin("salida_viajero");
        String tourId = createTour(author);
        String departure = createDeparture(author, tourId, 30);
        String other = createDeparture(author, tourId, 31);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);

        assertThat(cancel(null, tourId, departure, null).statusCode()).isEqualTo(401);
        assertThat(cancel(traveler, tourId, departure, null).statusCode()).isEqualTo(403);
        assertThat(cancel(author, tourId, departure, null).statusCode()).isEqualTo(204);

        JsonNode departures = json(send("GET", "/api/v1/tours/" + tourId + "/occurrences", null, null));
        assertThat(departures.findValuesAsString("id")).containsExactly(other);
        JsonNode booking = json(send("GET", "/api/v1/bookings/me", null, traveler)).get(0);
        assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(booking.get("cancelReason").asString()).isEqualTo("DEPARTURE_CANCELLED");
        assertThat(booking.get("cancelCategory").isNull()).isTrue();
        assertThat(booking.get("tourRemoved").asBoolean()).isFalse();
        assertThat(booking.get("departure").get("occurrenceId").asString()).isEqualTo(departure);

        assertThat(book(traveler, departure).statusCode()).isEqualTo(404);
        HttpResponse<String> again = cancel(author, tourId, departure, null);
        assertThat(again.statusCode()).isEqualTo(404);
        assertThat(again.body()).contains("OCCURRENCE_NOT_FOUND", "Esa salida ya no está disponible.").doesNotContain("con id");

        createDeparture(author, tourId, 30); // el mismo día a la misma hora
    }

    @Test
    @DisplayName("Con menos de 7 días y gente apuntada hace falta causa mayor; la nota no sale del servidor")
    void shouldRequireForceMajeureAtShortNotice() throws Exception {
        String author = registerAndLogin("urgente_autor");
        String traveler = registerAndLogin("urgente_viajero");
        String tourId = createTour(author);
        String departure = createDeparture(author, tourId, 3);
        String empty = createDeparture(author, tourId, 2);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);

        HttpResponse<String> refused = cancel(author, tourId, departure, null);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(refused.body()).contains("FORCE_MAJEURE_REQUIRED");
        assertThat(cancel(author, tourId, departure, "{\"category\": \"OTHER\", \"note\": \"  \"}").statusCode())
                .isEqualTo(400);
        assertThat(cancel(author, tourId, departure, "{\"category\": \"PEREZA\"}").statusCode()).isEqualTo(400);
        assertThat(cancel(author, tourId, departure,
                "{\"category\": \"OTHER\", \"note\": \"" + "a".repeat(501) + "\"}").statusCode()).isEqualTo(400);
        assertThat(json(send("GET", "/api/v1/bookings/me", null, traveler)).get(0).get("status").asString())
                .isEqualTo("CONFIRMED");

        assertThat(cancel(author, tourId, departure, "{\"category\": \"PERSONAL\", \"note\": \"gripe del guía\"}")
                .statusCode()).isEqualTo(204);

        HttpResponse<String> bookings = send("GET", "/api/v1/bookings/me", null, traveler);
        assertThat(bookings.body()).doesNotContain("gripe");
        assertThat(json(bookings).get(0).get("cancelReason").asString()).isEqualTo("FORCE_MAJEURE");
        assertThat(json(bookings).get(0).get("cancelCategory").asString()).isEqualTo("PERSONAL");
        assertThat(jdbc.queryForObject("SELECT cancel_note FROM tour_occurrences WHERE id = ?", String.class,
                UUID.fromString(departure))).isEqualTo("gripe del guía");

        // Sin nadie apuntado no hace falta motivo, aunque falten dos días.
        assertThat(cancel(author, tourId, empty, null).statusCode()).isEqualTo(204);
    }

    @Test
    @DisplayName("Una salida solo se cancela desde su propio tour")
    void shouldNotFindTheDepartureOfAnotherTour() throws Exception {
        String author = registerAndLogin("dos_tours_autor");
        String departure = createDeparture(author, createTour(author), 30);

        assertThat(cancel(author, createTour(author), departure, null).statusCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("Reservar justo mientras se cancela la salida nunca deja una reserva confirmada")
    void shouldNeverLeaveAConfirmedBookingBehind() throws Exception {
        String author = registerAndLogin("carrera2_autor");
        String traveler = registerAndLogin("carrera2_viajero");
        String tourId = createTour(author);
        for (int round = 0; round < 15; round++) {
            String departure = createDeparture(author, tourId, 30 + round);
            var barrier = new CyclicBarrier(2);
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var booking = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> book(traveler, departure)), executor);
                var removal = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> cancel(author, tourId, departure, null)), executor);
                assertThat(removal.join().statusCode()).isEqualTo(204);
                assertThat(booking.join().statusCode()).isIn(201, 404);
            }
        }
        for (JsonNode booking : json(send("GET", "/api/v1/bookings/me?limit=50", null, traveler))) {
            assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
        }
    }

    @Test
    @DisplayName("A tres días, o se cancela y nadie reserva, o alguien reserva y no se cancela")
    void shouldNeverCancelABookingThatArrivedFirst() throws Exception {
        String author = registerAndLogin("carrera3_autor");
        String traveler = registerAndLogin("carrera3_viajero");
        for (int round = 0; round < 15; round++) {
            String tourId = createTour(author);
            String departure = createDeparture(author, tourId, 3);
            var barrier = new CyclicBarrier(2);
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var booking = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> book(traveler, departure)), executor);
                var removal = CompletableFuture.supplyAsync(
                        () -> together(barrier, () -> cancel(author, tourId, departure, null)), executor);
                assertThat(removal.join().statusCode() + " " + booking.join().statusCode())
                        .as("ronda " + round).isIn("204 404", "409 201");
            }
        }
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

    private HttpResponse<String> cancel(String token, String tourId, String departure, String body) throws Exception {
        return send("POST", "/api/v1/tours/" + tourId + "/occurrences/" + departure + "/cancel", body, token);
    }

    private HttpResponse<String> book(String token, String departure) throws Exception {
        return send("POST", "/api/v1/bookings", "{\"occurrenceId\": \"" + departure + "\", \"seats\": 1}", token);
    }

    private String createTour(String token) throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/tours", """
                {
                  "name": "Tour con salidas", "description": "Paseo de prueba", "price": 10, "durationMinutes": 60,
                  "latitude": 41.4, "longitude": 2.17, "capacity": 10, "promoted": false,
                  "categories": ["cultura"], "imageUrls": [],
                  "stops": [{"name": "Inicio", "latitude": 41.4, "longitude": 2.17}]
                }
                """, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return json(response).get("id").asString();
    }

    private String createDeparture(String token, String tourId, int daysAhead) throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/tours/" + tourId + "/occurrences", """
                {"date": "%s", "startTime": "10:00:00", "endTime": "12:00:00", "capacity": 10}
                """.formatted(LocalDate.now().plusDays(daysAhead)), token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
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
