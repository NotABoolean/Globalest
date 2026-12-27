package com.sebas.globalest.booking.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BookingConcurrencyIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    @DisplayName("Doble clic simultáneo con la misma Idempotency-Key debe devolver la misma reserva sin duplicados")
    void shouldHandleSimultaneousDoubleClickWithSameIdempotencyKeyWithoutDuplicatingBooking() throws Exception {
        String companyJwt = registerAndLogin("bk_e2e_comp1", "bk.e2e.comp1@globalest.com", "COMPANY");
        String travelerJwt = registerAndLogin("bk_e2e_trav1", "bk.e2e.trav1@globalest.com", "TRAVELER");
        String tourId = createTour(companyJwt, "Tour Doble Clic", 10, "25.00");
        String occurrenceId = createOccurrence(companyJwt, tourId, 10);

        String payload = """
                {
                  "occurrenceId": "%s",
                  "seats": 2
                }
                """.formatted(occurrenceId);

        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(
                    () -> postBookingAtBarrier(payload, travelerJwt, "double-click-e2e-1", barrier),
                    executor
            );
            var req2 = CompletableFuture.supplyAsync(
                    () -> postBookingAtBarrier(payload, travelerJwt, "double-click-e2e-1", barrier),
                    executor
            );

            HttpResponse<String> resp1 = req1.join();
            HttpResponse<String> resp2 = req2.join();

            assertThat(resp1.statusCode()).isEqualTo(201);
            assertThat(resp2.statusCode()).isEqualTo(201);

            JsonNode json1 = jsonMapper.readTree(resp1.body());
            JsonNode json2 = jsonMapper.readTree(resp2.body());
            assertThat(json1.get("id").asString()).isEqualTo(json2.get("id").asString());
            assertThat(json1.get("totalPrice").decimalValue()).isEqualByComparingTo("50.00");
        }

        HttpResponse<String> myBookings = get("/api/v1/bookings/me", travelerJwt);
        assertThat(myBookings.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(myBookings.body())).hasSize(1);

        HttpResponse<String> mismatchConflict = postJson("/api/v1/bookings", """
                {
                  "occurrenceId": "%s",
                  "seats": 3
                }
                """.formatted(occurrenceId), travelerJwt, "double-click-e2e-1");
        assertThat(mismatchConflict.statusCode()).isEqualTo(409);
        assertThat(mismatchConflict.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(mismatchConflict.body()).contains("IDEMPOTENCY_CONFLICT");
    }

    @Test
    @DisplayName("5 peticiones concurrentes de 2 plazas sobre una salida de 5 plazas deben producir 2x201 y 3x409 sin overbooking")
    void shouldPreventOverbookingUnderConcurrentLoadAndReleaseSeatsOnCancel() throws Exception {
        String companyJwt = registerAndLogin("bk_e2e_comp2", "bk.e2e.comp2@globalest.com", "COMPANY");
        // El tour admite 50 personas, pero esta salida solo 5: mandan las plazas de la salida.
        String tourId = createTour(companyJwt, "Tour Capacidad Limitada", 50, "15.00");
        String occurrenceId = createOccurrence(companyJwt, tourId, 5);
        String otherOccurrenceId = createOccurrence(companyJwt, tourId, 5, LocalDate.now().plusDays(31));

        List<String> travelerJwts = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            travelerJwts.add(registerAndLogin(
                    "bk_load_trav_" + i,
                    "bk.load.trav" + i + "@globalest.com",
                    "TRAVELER"
            ));
        }

        String payload = """
                {
                  "occurrenceId": "%s",
                  "seats": 2
                }
                """.formatted(occurrenceId);

        record BookingAttempt(String travelerJwt, HttpResponse<String> response) {}

        var barrier = new CyclicBarrier(5);
        List<BookingAttempt> attempts;
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<BookingAttempt>> futures = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                String jwt = travelerJwts.get(i);
                String key = "concurrent-load-" + i;
                futures.add(CompletableFuture.supplyAsync(
                        () -> new BookingAttempt(jwt, postBookingAtBarrier(payload, jwt, key, barrier)),
                        executor
                ));
            }
            attempts = futures.stream().map(CompletableFuture::join).toList();
        }

        List<BookingAttempt> succeeded = attempts.stream()
                .filter(a -> a.response().statusCode() == 201)
                .toList();
        List<BookingAttempt> rejected = attempts.stream()
                .filter(a -> a.response().statusCode() == 409)
                .toList();

        assertThat(succeeded).hasSize(2);
        assertThat(rejected).hasSize(3);
        for (BookingAttempt failed : rejected) {
            assertThat(failed.response().headers().firstValue("Content-Type").orElse(""))
                    .contains("application/problem+json");
            assertThat(failed.response().body()).contains("INSUFFICIENT_CAPACITY");
        }

        String firstBookingId = jsonMapper.readTree(succeeded.getFirst().response().body()).get("id").asString();
        String ownerJwt = succeeded.getFirst().travelerJwt();
        String rejectedTravelerJwt = rejected.getFirst().travelerJwt();

        HttpResponse<String> unauthorizedCancel = postJson(
                "/api/v1/bookings/" + firstBookingId + "/cancel",
                "",
                rejectedTravelerJwt,
                null
        );
        assertThat(unauthorizedCancel.statusCode()).isEqualTo(409);
        assertThat(unauthorizedCancel.body()).contains("BOOKING_CANCELLATION_NOT_ALLOWED");

        HttpResponse<String> ownerCancel = postJson(
                "/api/v1/bookings/" + firstBookingId + "/cancel",
                "",
                ownerJwt,
                null
        );
        assertThat(ownerCancel.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(ownerCancel.body()).get("status").asString()).isEqualTo("CANCELLED");

        HttpResponse<String> rebooked = postJson(
                "/api/v1/bookings",
                payload,
                rejectedTravelerJwt,
                "after-cancel-rebook"
        );
        assertThat(rebooked.statusCode()).isEqualTo(201);

        // La otra salida del mismo tour conserva todas sus plazas.
        JsonNode occurrences = jsonMapper.readTree(get("/api/v1/tours/" + tourId + "/occurrences", null).body());
        for (JsonNode occurrence : occurrences) {
            int expected = occurrence.get("id").asString().equals(otherOccurrenceId) ? 5 : 1;
            assertThat(occurrence.get("availableSeats").asInt()).isEqualTo(expected);
            assertThat(occurrence.get("timeZone").asString()).isEqualTo("Europe/Madrid");
        }
        assertThat(occurrences).hasSize(2);
    }

    @Test
    @DisplayName("El autor del tour intentando reservar su propio tour debe recibir 422 SELF_BOOKING_NOT_ALLOWED")
    void shouldRejectSelfBookingWith422ProblemDetail() throws Exception {
        String companyJwt = registerAndLogin("bk_e2e_self", "bk.e2e.self@globalest.com", "COMPANY");
        String tourId = createTour(companyJwt, "Tour Propio", 10, "20.00");
        String occurrenceId = createOccurrence(companyJwt, tourId, 10);

        HttpResponse<String> response = postJson("/api/v1/bookings", """
                {
                  "occurrenceId": "%s",
                  "seats": 1
                }
                """.formatted(occurrenceId), companyJwt, "self-booking-key");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(response.body()).contains("SELF_BOOKING_NOT_ALLOWED");
    }

    @Test
    @DisplayName("Una salida pasada no se puede publicar y una inexistente no se puede reservar")
    void shouldRejectPastDeparturesAndUnknownOnes() throws Exception {
        String companyJwt = registerAndLogin("bk_e2e_past", "bk.e2e.past@globalest.com", "COMPANY");
        String tourId = createTour(companyJwt, "Tour Pasado", 10, "20.00");

        HttpResponse<String> past = postJson(
                "/api/v1/tours/" + tourId + "/occurrences",
                occurrenceJson(LocalDate.now().minusDays(2), 10),
                companyJwt,
                null
        );
        assertThat(past.statusCode()).isEqualTo(400);
        assertThat(past.body()).contains("ya han pasado");

        HttpResponse<String> unknown = postJson("/api/v1/bookings", """
                { "occurrenceId": "%s", "seats": 1 }
                """.formatted(tourId), companyJwt, null);
        assertThat(unknown.statusCode()).isEqualTo(404);
        assertThat(unknown.body()).contains("OCCURRENCE_NOT_FOUND");
    }

    private String createOccurrence(String companyJwt, String tourId, int capacity) throws Exception {
        return createOccurrence(companyJwt, tourId, capacity, LocalDate.now().plusDays(30));
    }

    private String createOccurrence(String companyJwt, String tourId, int capacity, LocalDate date) throws Exception {
        HttpResponse<String> response = postJson(
                "/api/v1/tours/" + tourId + "/occurrences",
                occurrenceJson(date, capacity),
                companyJwt,
                null
        );
        assertThat(response.statusCode()).isEqualTo(201);
        return jsonMapper.readTree(response.body()).get("id").asString();
    }

    private static String occurrenceJson(LocalDate date, int capacity) {
        return """
                { "date": "%s", "startTime": "10:00:00", "endTime": "12:00:00", "capacity": %d }
                """.formatted(date, capacity);
    }

    private static String companyNameJson(String role, String username) {
        return "COMPANY".equals(role) ? "\"Test Company " + username + "\"" : "null";
    }

    private String registerAndLogin(String username, String email, String role) throws Exception {
        HttpResponse<String> reg = postJson("/api/v1/users/register", """
                {
                  "username": "%s",
                  "firstName": "Test",
                  "lastName": "User",
                  "email": "%s",
                  "password": "gato-negro-2026!",
                  "role": "%s",
                  "companyName": %s
                }
                """.formatted(username, email, role, companyNameJson(role, username)), null, null);
        assertThat(reg.statusCode()).isEqualTo(201);

        HttpResponse<String> login = postJson("/api/v1/auth/login", """
                {
                  "email": "%s",
                  "password": "gato-negro-2026!"
                }
                """.formatted(email), null, null);
        assertThat(login.statusCode()).isEqualTo(200);
        return jsonMapper.readTree(login.body()).get("accessToken").asString();
    }

    private String createTour(String companyJwt, String name, int capacity, String price) throws Exception {
        HttpResponse<String> response = postJson("/api/v1/tours", """
                {
                  "name": "%s",
                  "description": "Tour para pruebas E2E de reservas",
                  "price": %s,
                  "durationMinutes": 90,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": %d,
                  "promoted": true
                }
                """.formatted(name, price, capacity), companyJwt, null);
        assertThat(response.statusCode()).isEqualTo(201);
        return jsonMapper.readTree(response.body()).get("id").asString();
    }

    private HttpResponse<String> postBookingAtBarrier(
            String json,
            String bearerJwt,
            String idempotencyKey,
            CyclicBarrier barrier
    ) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
            return postJson("/api/v1/bookings", json, bearerJwt, idempotencyKey);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private HttpResponse<String> postJson(
            String path,
            String json,
            String bearerJwt,
            String idempotencyKey
    ) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearerJwt != null) {
            builder.header("Authorization", "Bearer " + bearerJwt);
        }
        if (idempotencyKey != null) {
            builder.header("Idempotency-Key", idempotencyKey);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String bearerJwt) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path)).GET();
        if (bearerJwt != null) {
            builder.header("Authorization", "Bearer " + bearerJwt);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
