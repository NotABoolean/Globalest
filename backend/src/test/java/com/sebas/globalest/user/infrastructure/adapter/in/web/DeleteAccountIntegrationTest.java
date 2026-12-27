package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Eliminar una cuenta de principio a fin, con PostgreSQL, Redis y el disco de verdad.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "globalest.security.rate-limit.enabled=false"
)
class DeleteAccountIntegrationTest {

    private static final String PASSWORD = "gato-negro-2026!";
    private static final String BOX = "/api/v1/tours/map?minLat=41&minLon=1&maxLat=42&maxLon=3";

    @TempDir
    static Path uploads;

    @DynamicPropertySource
    static void useTemporaryUploads(DynamicPropertyRegistry registry) {
        registry.add("globalest.media.upload-dir", () -> uploads.toAbsolutePath().toString());
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("Quien publica se va: sus tours desaparecen, lo reservado se cancela y no queda nada suyo")
    void shouldEraseAnAuthor() throws Exception {
        JsonNode author = registerAndLogin("adios_autor");
        String authorToken = author.get("accessToken").asString();
        String traveler = registerAndLogin("adios_viajero").get("accessToken").asString();

        String tourPhoto = json(upload("/api/v1/media/tours", authorToken)).get("url").asString();
        String sharedPhoto = json(upload("/api/v1/media/tours", traveler)).get("url").asString();
        String profilePhoto = json(upload("/api/v1/users/me/photo", authorToken)).get("photo").asString();
        String booked = createTour(authorToken, "Tour con reservas", tourPhoto, sharedPhoto);
        String empty = createTour(authorToken, "Tour vacio");
        String others = createTour(traveler, "Tour ajeno", sharedPhoto);
        String past = createDeparture(authorToken, booked);
        assertThat(book(traveler, past).statusCode()).isEqualTo(201);
        jdbc.update("UPDATE tour_occurrences SET occurrence_date = ? WHERE id = ?",
                LocalDate.now().minusDays(5), UUID.fromString(past));
        String upcoming = createDeparture(authorToken, booked);
        assertThat(book(traveler, upcoming).statusCode()).isEqualTo(201);

        // Con la contraseña mal, o sin sesión, no pasa nada.
        assertThat(deleteAccount(null, PASSWORD).statusCode()).isEqualTo(401);
        HttpResponse<String> wrong = deleteAccount(authorToken, "otra-contraseña");
        assertThat(wrong.statusCode()).isEqualTo(422);
        assertThat(wrong.body()).contains("WRONG_PASSWORD");
        assertThat(send("GET", BOX, null, null).body()).contains(booked, empty);

        assertThat(deleteAccount(authorToken, PASSWORD).statusCode()).isEqualTo(204);

        assertThat(send("GET", BOX, null, null).body()).contains(others).doesNotContain(booked, empty);
        assertThat(send("GET", "/api/v1/tours/" + booked, null, null).statusCode()).isEqualTo(404);
        for (JsonNode booking : json(send("GET", "/api/v1/bookings/me", null, traveler))) {
            boolean isPast = booking.get("departure").get("occurrenceId").asString().equals(past);
            assertThat(booking.get("status").asString()).isEqualTo(isPast ? "CONFIRMED" : "CANCELLED");
            assertThat(booking.get("tourName").asString()).isEqualTo("Tour con reservas");
            assertThat(booking.get("tourRemoved").asBoolean()).isTrue();
        }

        // La sesión se corta y los datos quedan libres para otra cuenta.
        assertThat(send("GET", "/api/v1/users/me", null, authorToken).statusCode()).isEqualTo(404);
        assertThat(send("POST", "/api/v1/auth/refresh",
                "{\"refreshToken\": \"" + author.get("refreshToken").asString() + "\"}", null).statusCode()).isEqualTo(401);
        assertThat(login("adios_autor").statusCode()).isEqualTo(401);
        assertThat(count("SELECT count(*) FROM users WHERE username = 'adios_autor'")).isZero();
        assertThat(count("SELECT count(*) FROM tours WHERE id = '" + empty + "'")).isZero();
        assertThat(count("SELECT count(*) FROM tours WHERE id = '" + booked + "' AND author_id IS NULL AND description = ''"))
                .isEqualTo(1);
        registerAndLogin("adios_autor");

        // Sus fotos se borran del disco; la que también usa otra persona, no.
        assertThat(photoStatus(tourPhoto)).isEqualTo(404);
        assertThat(photoStatus("/api/v1/media/tours/" + profilePhoto)).isEqualTo(404);
        assertThat(photoStatus(sharedPhoto)).isEqualTo(200);
    }

    @Test
    @DisplayName("Quien viaja se va: libera su plaza y su reseña se queda sin nombre, con la misma nota")
    void shouldEraseATraveler() throws Exception {
        String author = registerAndLogin("queda_autor").get("accessToken").asString();
        String traveler = registerAndLogin("marcha_viajero").get("accessToken").asString();
        String tourId = createTour(author, "Tour que sigue");
        String departure = createDeparture(author, tourId);
        assertThat(book(traveler, departure).statusCode()).isEqualTo(201);
        assertThat(send("POST", "/api/v1/tours/" + tourId + "/reviews",
                "{\"rating\": 4, \"comment\": \"Muy bien\"}", traveler).statusCode()).isEqualTo(201);

        assertThat(deleteAccount(traveler, PASSWORD).statusCode()).isEqualTo(204);

        JsonNode reviews = json(send("GET", "/api/v1/tours/" + tourId + "/reviews", null, null));
        assertThat(reviews.get("averageRating").asDouble()).isEqualTo(4.0);
        JsonNode review = reviews.get("reviews").get(0);
        assertThat(review.get("comment").asString()).isEqualTo("Muy bien");
        assertThat(review.get("userId").isNull()).isTrue();
        assertThat(review.get("authorUsername").isNull()).isTrue();

        JsonNode dates = json(send("GET", "/api/v1/tours/" + tourId + "/occurrences", null, null));
        assertThat(dates.get(0).get("availableSeats").asInt()).isEqualTo(10);

        // Su access token aún no ha caducado, pero ya no puede dejar nada nuevo.
        assertThat(book(traveler, departure).statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(count("SELECT count(*) FROM bookings WHERE tour_id = '" + tourId + "'")).isZero();
    }

    @Test
    @DisplayName("Un autor se va aunque alguien salga mañana: se cancela todo, sin decir que ha cerrado la cuenta")
    void shouldCancelEverythingWhenAnAuthorLeaves() throws Exception {
        String author = registerAndLogin("prisa_autor").get("accessToken").asString();
        String traveler = registerAndLogin("prisa_viajero").get("accessToken").asString();
        String tourId = createTour(author, "Tour de mañana");
        String tomorrow = createDeparture(author, tourId, 1);
        String cancelledBefore = createDeparture(author, tourId, 3);
        assertThat(book(traveler, tomorrow).statusCode()).isEqualTo(201);
        assertThat(send("POST", "/api/v1/tours/" + tourId + "/occurrences/" + cancelledBefore + "/cancel",
                "{\"category\": \"PERSONAL\", \"note\": \"gripe\"}", author).statusCode()).isEqualTo(204);

        assertThat(deleteAccount(author, PASSWORD).statusCode()).isEqualTo(204);

        JsonNode booking = json(send("GET", "/api/v1/bookings/me", null, traveler)).get(0);
        assertThat(booking.get("status").asString()).isEqualTo("CANCELLED");
        assertThat(booking.get("cancelReason").asString()).isEqualTo("TOUR_UNAVAILABLE");
        assertThat(count("SELECT count(*) FROM bookings WHERE tour_id = '" + tourId
                + "' AND cancel_reason = 'ACCOUNT_CLOSED'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM tour_occurrences WHERE id = '" + tomorrow
                + "' AND cancel_reason = 'ACCOUNT_CLOSED'")).isEqualTo(1);
        // La nota podía contener datos de salud de quien se ha ido.
        assertThat(count("SELECT count(*) FROM tour_occurrences WHERE id = '" + cancelledBefore
                + "' AND cancel_note IS NULL")).isEqualTo(1);
    }

    @Test
    @DisplayName("Dos autores con reservas cruzadas cierran a la vez: los dos se van sin error")
    void shouldLetTwoAuthorsLeaveAtOnce() throws Exception {
        for (int round = 0; round < 10; round++) {
            String one = registerAndLogin("cruce_a" + round).get("accessToken").asString();
            String two = registerAndLogin("cruce_b" + round).get("accessToken").asString();
            String tourOfOne = createTour(one, "Tour de uno");
            String tourOfTwo = createTour(two, "Tour de dos");
            for (int day = 20; day < 25; day++) {
                assertThat(book(two, createDeparture(one, tourOfOne, day)).statusCode()).isEqualTo(201);
                assertThat(book(one, createDeparture(two, tourOfTwo, day)).statusCode()).isEqualTo(201);
            }

            var barrier = new CyclicBarrier(2);
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var first = executor.submit(() -> {
                    barrier.await();
                    return deleteAccount(one, PASSWORD);
                });
                var second = executor.submit(() -> {
                    barrier.await();
                    return deleteAccount(two, PASSWORD);
                });
                assertThat(List.of(first.get().statusCode(), second.get().statusCode()))
                        .as("ronda " + round).containsExactly(204, 204);
            }
        }
    }

    private HttpResponse<String> deleteAccount(String token, String password) throws Exception {
        return send("POST", "/api/v1/users/me/delete", "{\"currentPassword\": \"" + password + "\"}", token);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private HttpResponse<String> book(String token, String departure) throws Exception {
        return send("POST", "/api/v1/bookings", "{\"occurrenceId\": \"" + departure + "\", \"seats\": 1}", token);
    }

    private String createTour(String token, String name, String... photos) throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/tours", """
                {
                  "name": "%s", "description": "Paseo de prueba", "price": 10, "durationMinutes": 60,
                  "latitude": 41.4, "longitude": 2.17, "capacity": 10, "promoted": false,
                  "categories": ["cultura"], "imageUrls": %s,
                  "stops": [{"name": "Inicio", "latitude": 41.4, "longitude": 2.17}]
                }
                """.formatted(name, jsonMapper.writeValueAsString(photos)), token);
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
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return json(response).get("id").asString();
    }

    private JsonNode registerAndLogin(String username) throws Exception {
        assertThat(send("POST", "/api/v1/users/register", """
                {
                  "username": "%1$s", "firstName": "Test", "lastName": "User",
                  "email": "%1$s@globalest.com", "password": "%2$s", "role": "TRAVELER"
                }
                """.formatted(username, PASSWORD), null).statusCode()).isEqualTo(201);
        return json(login(username));
    }

    private HttpResponse<String> login(String username) throws Exception {
        return send("POST", "/api/v1/auth/login",
                "{\"identifier\": \"" + username + "\", \"password\": \"" + PASSWORD + "\"}", null);
    }

    private HttpResponse<String> upload(String path, String token) throws Exception {
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB), "png", png);
        var body = new ByteArrayOutputStream();
        body.write("--limite\r\nContent-Disposition: form-data; name=\"file\"; filename=\"yo.png\"\r\nContent-Type: image/png\r\n\r\n"
                .getBytes(StandardCharsets.UTF_8));
        body.write(png.toByteArray());
        body.write("\r\n--limite--\r\n".getBytes(StandardCharsets.UTF_8));
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=limite")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isLessThan(300);
        return response;
    }

    private int photoStatus(String url) throws Exception {
        return send("GET", url.replaceFirst("^https?://[^/]+", ""), null, null).statusCode();
    }

    private HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(uri(path))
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

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
