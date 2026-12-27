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

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TourIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    @DisplayName("Debe validar privilegio de promoción, poblar caché Redis post-commit y buscar por radio/bbox")
    void shouldEnforcePromotionPrivilegeAndSearchToursByRadiusAndBbox() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        String travelerJwt = registerAndLogin(client, "tour_traveler", "tour.traveler@globalest.com", "TRAVELER");
        String companyJwt = registerAndLogin(client, "tour_company", "tour.company@globalest.com", "COMPANY");

        HttpResponse<String> forbiddenPromo = postJson(client, "/api/v1/tours", """
                {
                  "name": "Intento Promoción Traveler",
                  "description": "No permitido para traveler",
                  "price": 10.00,
                  "durationMinutes": 60,
                  "latitude": 40.4155,
                  "longitude": -3.7074,
                  "capacity": 10,
                  "promoted": true
                }
                """, travelerJwt);
        assertThat(forbiddenPromo.statusCode()).isEqualTo(403);
        assertThat(forbiddenPromo.body()).contains("TOUR_PROMOTION_NOT_ALLOWED");

        HttpResponse<String> plazaResponse = postJson(client, "/api/v1/tours", """
                {
                  "name": "Ruta Plaza Mayor",
                  "description": "Ruta comunitaria gratuita",
                  "price": 0.00,
                  "durationMinutes": 90,
                  "latitude": 40.4155,
                  "longitude": -3.7074,
                  "capacity": 12,
                  "promoted": false
                }
                """, travelerJwt);
        assertThat(plazaResponse.statusCode()).isEqualTo(201);
        String plazaId = jsonMapper.readTree(plazaResponse.body()).get("id").asString();

        HttpResponse<String> retiroResponse = postJson(client, "/api/v1/tours", """
                {
                  "name": "Retiro Promocionado",
                  "description": "Tour oficial empresa",
                  "price": 29.99,
                  "durationMinutes": 120,
                  "latitude": 40.4153,
                  "longitude": -3.6845,
                  "capacity": 20,
                  "promoted": true
                }
                """, companyJwt);
        assertThat(retiroResponse.statusCode()).isEqualTo(201);
        String retiroId = jsonMapper.readTree(retiroResponse.body()).get("id").asString();

        HttpResponse<String> tokyoResponse = postJson(client, "/api/v1/tours", """
                {
                  "name": "Tokyo Tour",
                  "description": "Lejos de Madrid",
                  "price": 80.00,
                  "durationMinutes": 180,
                  "latitude": 35.6762,
                  "longitude": 139.6503,
                  "capacity": 15,
                  "promoted": true
                }
                """, companyJwt);
        assertThat(tokyoResponse.statusCode()).isEqualTo(201);
        String tokyoId = jsonMapper.readTree(tokyoResponse.body()).get("id").asString();

        HttpResponse<String> nearbyResponse = get(client, "/api/v1/tours/nearby?lat=40.416775&lon=-3.703790&radiusMeters=3500", null);
        assertThat(nearbyResponse.statusCode()).isEqualTo(200);
        assertThat(nearbyResponse.headers().firstValue("Set-Cookie").orElse(""))
                .contains("globalest_guest_id=");

        JsonNode nearbyJson = jsonMapper.readTree(nearbyResponse.body());
        assertThat(nearbyJson).hasSizeGreaterThanOrEqualTo(2);
        List<String> nearbyIds = nearbyJson.findValuesAsString("id");
        assertThat(nearbyIds).doesNotContain(tokyoId);
        assertThat(nearbyIds.indexOf(retiroId)).isLessThan(nearbyIds.indexOf(plazaId));

        HttpResponse<String> bboxResponse = get(client, "/api/v1/tours/bbox?minLat=40.38&minLon=-3.75&maxLat=40.45&maxLon=-3.65", null);
        assertThat(bboxResponse.statusCode()).isEqualTo(200);
        List<String> bboxIds = jsonMapper.readTree(bboxResponse.body()).findValuesAsString("id");
        assertThat(bboxIds).contains(retiroId, plazaId).doesNotContain(tokyoId);
    }

    @Test
    @DisplayName("Historial de invitado por cookie HttpOnly y de usuario autenticado deben quedar aislados")
    void shouldTrackAnonymousGuestHistoryViaCookieSeparatelyFromAuthenticatedUserHistory() throws Exception {
        HttpClient adminClient = HttpClient.newHttpClient();
        String companyJwt = registerAndLogin(adminClient, "hist_company", "hist.company@globalest.com", "COMPANY");
        String travelerJwt = registerAndLogin(adminClient, "hist_traveler", "hist.traveler@globalest.com", "TRAVELER");

        String tour1Id = createCompanyTour(adminClient, companyJwt, "Tour Histórico 1");
        String tour2Id = createCompanyTour(adminClient, companyJwt, "Tour Histórico 2");

        HttpClient guestClient = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .build();

        HttpResponse<String> initialHistory = get(guestClient, "/api/v1/tours/history", null);
        assertThat(initialHistory.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(initialHistory.body())).isEmpty();
        assertThat(initialHistory.headers().firstValue("Set-Cookie").orElse(""))
                .contains("globalest_guest_id=");

        assertThat(get(guestClient, "/api/v1/tours/" + tour1Id, null).statusCode()).isEqualTo(200);
        Thread.sleep(5);
        assertThat(get(guestClient, "/api/v1/tours/" + tour2Id, null).statusCode()).isEqualTo(200);
        Thread.sleep(5);
        assertThat(get(guestClient, "/api/v1/tours/" + tour1Id, null).statusCode()).isEqualTo(200);

        HttpResponse<String> guestHistory = get(guestClient, "/api/v1/tours/history", null);
        assertThat(guestHistory.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(guestHistory.body()).findValuesAsString("id"))
                .containsExactly(tour1Id, tour2Id);

        assertThat(get(adminClient, "/api/v1/tours/" + tour2Id, travelerJwt).statusCode()).isEqualTo(200);
        HttpResponse<String> userHistory = get(adminClient, "/api/v1/tours/history", travelerJwt);
        assertThat(userHistory.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(userHistory.body()).findValuesAsString("id"))
                .containsExactly(tour2Id);
    }

    private String createCompanyTour(HttpClient client, String jwt, String name) throws Exception {
        HttpResponse<String> response = postJson(client, "/api/v1/tours", """
                {
                  "name": "%s",
                  "description": "Tour de prueba historial",
                  "price": 15.00,
                  "durationMinutes": 60,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": 10,
                  "promoted": true
                }
                """.formatted(name), jwt);
        assertThat(response.statusCode()).isEqualTo(201);
        return jsonMapper.readTree(response.body()).get("id").asString();
    }

    private static String companyNameJson(String role, String username) {
        return "COMPANY".equals(role) ? "\"Test Company " + username + "\"" : "null";
    }

    private String registerAndLogin(HttpClient client, String username, String email, String role) throws Exception {
        HttpResponse<String> registerResponse = postJson(client, "/api/v1/users/register", """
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
        assertThat(registerResponse.statusCode()).isEqualTo(201);

        HttpResponse<String> loginResponse = postJson(client, "/api/v1/auth/login", """
                {
                  "email": "%s",
                  "password": "gato-negro-2026!"
                }
                """.formatted(email), null);
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        return jsonMapper.readTree(loginResponse.body()).get("accessToken").asString();
    }

    private HttpResponse<String> postJson(HttpClient client, String path, String json, String bearerJwt) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearerJwt != null) {
            builder.header("Authorization", "Bearer " + bearerJwt);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(HttpClient client, String path, String bearerJwt) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path)).GET();
        if (bearerJwt != null) {
            builder.header("Authorization", "Bearer " + bearerJwt);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
