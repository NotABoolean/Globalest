package com.sebas.globalest.tour.infrastructure.adapter.in.web;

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

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TourExtrasAndReviewsIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    @DisplayName("Flujo E2E completo de categorías, imágenes, /mine, horarios y reseñas")
    void shouldHandleTourExtrasOccurrencesAndReviewsEndToEnd() throws Exception {
        String companyJwt = registerAndLogin("extras_comp", "extras.comp@globalest.com", "COMPANY");
        String travelerJwt = registerAndLogin("extras_trav", "extras.trav@globalest.com", "TRAVELER");

        HttpResponse<String> createTourResp = postJson("/api/v1/tours", """
                {
                  "name": "Tour Tapas y Arte",
                  "description": "Ruta gastronómica y cultural",
                  "price": 32.00,
                  "durationMinutes": 150,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": 16,
                  "promoted": true,
                  "categories": ["Gastronomia", "Cultura"],
                  "imageUrls": ["https://example.com/tapas.jpg"],
                  "stops": [
                    {"name": "Mercado de San Miguel", "latitude": 40.415400, "longitude": -3.709000},
                    {"name": "Museo Guggenheim", "latitude": 43.268700, "longitude": -2.934000}
                  ]
                }
                """, companyJwt);
        assertThat(createTourResp.statusCode()).isEqualTo(201);

        JsonNode tourJson = jsonMapper.readTree(createTourResp.body());
        String tourId = tourJson.get("id").asString();
        assertThat(tourJson.get("categories").toString()).contains("gastronomia", "cultura");
        assertThat(tourJson.get("imageUrls").toString()).contains("https://example.com/tapas.jpg");

        assertThat(tourJson.get("stops").get(1).get("position").asInt()).isEqualTo(2);

        // Se encuentra buscando en Bilbao (por su segunda parada) y por el nombre de esa parada.
        HttpResponse<String> nearSecondStop = get(
                "/api/v1/tours/nearby?lat=43.268700&lon=-2.934000&radiusMeters=1000&q=guggenheim", null);
        assertThat(nearSecondStop.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(nearSecondStop.body()).findValuesAsString("id")).contains(tourId);

        HttpResponse<String> mineUnauth = get("/api/v1/tours/mine", null);
        assertThat(mineUnauth.statusCode()).isEqualTo(401);

        HttpResponse<String> mineResp = get("/api/v1/tours/mine", companyJwt);
        assertThat(mineResp.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(mineResp.body()).findValuesAsString("id")).contains(tourId);

        HttpResponse<String> matchingCategory = get(
                "/api/v1/tours/nearby?lat=40.416775&lon=-3.703790&radiusMeters=2000&category=gastronomia",
                null
        );
        assertThat(matchingCategory.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(matchingCategory.body()).findValuesAsString("id")).contains(tourId);

        HttpResponse<String> nonMatchingCategory = get(
                "/api/v1/tours/nearby?lat=40.416775&lon=-3.703790&radiusMeters=2000&category=senderismo",
                null
        );
        assertThat(nonMatchingCategory.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(nonMatchingCategory.body()).findValuesAsString("id")).doesNotContain(tourId);

        String occBody = """
                {
                  "date": "%s",
                  "startTime": "18:00:00",
                  "endTime": "20:30:00",
                  "capacity": 16
                }
                """.formatted(java.time.LocalDate.now().plusDays(30));
        HttpResponse<String> createOccCompany = postJson("/api/v1/tours/" + tourId + "/occurrences", occBody, companyJwt);
        assertThat(createOccCompany.statusCode()).isEqualTo(201);

        // Un doble clic, o repetir la fecha sin querer, no crea otra salida igual.
        HttpResponse<String> repeatedOcc = postJson("/api/v1/tours/" + tourId + "/occurrences", occBody, companyJwt);
        assertThat(repeatedOcc.statusCode()).isEqualTo(409);
        assertThat(repeatedOcc.body()).contains("DUPLICATE_OCCURRENCE");

        HttpResponse<String> createOccTraveler = postJson("/api/v1/tours/" + tourId + "/occurrences", occBody, travelerJwt);
        assertThat(createOccTraveler.statusCode()).isEqualTo(403);

        HttpResponse<String> listOccResp = get("/api/v1/tours/" + tourId + "/occurrences", null);
        assertThat(listOccResp.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(listOccResp.body())).hasSize(1);

        String reviewBody = """
                {
                  "rating": 5,
                  "comment": "Experiencia excelente"
                }
                """;
        HttpResponse<String> firstReview = postJson("/api/v1/tours/" + tourId + "/reviews", reviewBody, travelerJwt);
        assertThat(firstReview.statusCode()).isEqualTo(201);

        HttpResponse<String> duplicateReview = postJson("/api/v1/tours/" + tourId + "/reviews", reviewBody, travelerJwt);
        assertThat(duplicateReview.statusCode()).isEqualTo(409);
        assertThat(duplicateReview.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(duplicateReview.body()).contains("DUPLICATE_REVIEW");

        HttpResponse<String> listReviewsResp = get("/api/v1/tours/" + tourId + "/reviews", null);
        assertThat(listReviewsResp.statusCode()).isEqualTo(200);
        JsonNode reviewsJson = jsonMapper.readTree(listReviewsResp.body());
        assertThat(reviewsJson.get("totalReviews").asLong()).isEqualTo(1L);
        assertThat(reviewsJson.get("averageRating").asDouble()).isEqualTo(5.0);
        assertThat(reviewsJson.get("reviews").get(0).get("authorUsername").asString()).isNotBlank();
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
                """.formatted(username, email, role, companyNameJson(role, username)), null);
        assertThat(reg.statusCode()).isEqualTo(201);

        HttpResponse<String> login = postJson("/api/v1/auth/login", """
                {
                  "email": "%s",
                  "password": "gato-negro-2026!"
                }
                """.formatted(email), null);
        assertThat(login.statusCode()).isEqualTo(200);
        return jsonMapper.readTree(login.body()).get("accessToken").asString();
    }

    private HttpResponse<String> postJson(String path, String json, String bearerJwt) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearerJwt != null) {
            builder.header("Authorization", "Bearer " + bearerJwt);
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
